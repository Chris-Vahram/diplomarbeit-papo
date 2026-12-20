package at.papo.partnerportal.shop;

import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.partner.Partner;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Whole-shop publication (shop-publication spec, unify-shop-publication): the shop draft
// becomes the new immutable live snapshot, the replaced one is kept as previous snapshot, and
// "Vorherigen Stand laden" copies the previous snapshot back into the draft.
@ApplicationScoped
public class ShopPublicationService {

    static final String SHOP_CONFLICT = "Der Shop wurde inzwischen geändert. Bitte neu laden.";
    static final String NO_CHANGES = "Es gibt keine Änderungen zum Veröffentlichen.";
    static final String RESTORE_LOCKED = "Diese Version ändert Bereiche, die Ihr Unternehmen festlegt. "
            + "Sie kann deshalb nicht wiederhergestellt werden.";
    static final String NO_PREVIOUS = "Es gibt keinen vorherigen Stand.";

    @Inject
    PartnerShopService shopService;

    @Inject
    ShopPageService pageService;

    @Inject
    ShopEditorService editorService;

    @Inject
    ShopResolver resolver;

    public boolean draftChanged(PartnerShop shop) {
        return shopService.draftChanged(shop);
    }

    public boolean restorable(PartnerShop shop) {
        return ShopSnapshot.count("shop = ?1 and kind = ?2", shop, ShopSnapshot.Kind.PREVIOUS) > 0;
    }

    // One transaction: revision check, validation of the whole draft, then PREVIOUS deleted,
    // LIVE becomes PREVIOUS and the draft is inserted as new LIVE.
    // Goes live directly, without the review decision of ShopReviewService (initial states and
    // tests of the publication mechanics); the partner's publish action goes through ShopReviewService.
    @Transactional
    public ShopPageListDto publish(Partner partner, Long draftRevision) {
        PartnerShop shop = checkedShop(partner, draftRevision);
        ShopState draft = pageService.draftState(shop);
        if (pageService.snapshot(shop, ShopSnapshot.Kind.LIVE).filter(draft::sameAs).isPresent()) {
            throw new ApiException(409, NO_CHANGES);
        }
        goLive(shop, draft.json().toString(), "partner:" + partner.id);
        return editorService.pageList(shop, null);
    }

    // Locked shop after the revision check and the validation of the whole draft.
    PartnerShop checkedShop(Partner partner, Long draftRevision) {
        PartnerShop shop = lockedShop(partner);
        if (draftRevision == null) {
            throw new ApiException(400, "Die Versionsangabe fehlt. Bitte die Seite neu laden.");
        }
        if (draftRevision != shop.draftRevision) {
            throw new ApiException(409, SHOP_CONFLICT);
        }
        validate(shop);
        return shop;
    }

    // PREVIOUS deleted, LIVE becomes PREVIOUS and the content is inserted as new LIVE.
    void goLive(PartnerShop shop, String content, String createdBy) {
        ShopSnapshot live = ShopSnapshot.of(shop, ShopSnapshot.Kind.LIVE).orElse(null);
        ShopSnapshot.delete("shop = ?1 and kind = ?2", shop, ShopSnapshot.Kind.PREVIOUS);
        ShopSnapshot.flush();
        if (live != null) {
            live.kind = ShopSnapshot.Kind.PREVIOUS;
            ShopSnapshot.flush();
        }
        ShopSnapshot snapshot = new ShopSnapshot();
        snapshot.shop = shop;
        snapshot.kind = ShopSnapshot.Kind.LIVE;
        snapshot.content = content;
        snapshot.createdAt = Instant.now();
        snapshot.createdBy = createdBy;
        snapshot.persist();
        ShopSnapshot.flush();
    }

    // The previous snapshot replaces the whole draft; the live shop stays unchanged. Pages of
    // the snapshot deleted from the draft since come back as new free pages, draft pages the
    // snapshot does not know are removed.
    @Transactional
    public ShopPageListDto restore(Partner partner) {
        PartnerShop shop = lockedShop(partner);
        long before = shop.draftRevision;
        ShopState previous = pageService.snapshot(shop, ShopSnapshot.Kind.PREVIOUS)
                .orElseThrow(() -> new ApiException(409, NO_PREVIOUS));
        // Restoring is one change of the whole draft: it may only touch what the company lets the
        // partner change (pages, navigation, SEO, design, sections), compared as visitors see it.
        ShopPermissions permissions = resolver.permissions(shop.partner.company);
        List<ShopDiff.Entry> changes = ShopDiff.compute(resolver.editorState(shop, pageService.draftState(shop)),
                resolver.editorState(shop, previous));
        if (changes.stream().anyMatch(entry -> ShopPermissionPoint.of(entry).filter(permissions::locked).isPresent())) {
            throw new ApiException(403, RESTORE_LOCKED);
        }
        Map<Long, ShopPage> draftPages = new HashMap<>();
        ShopPageService.designablePages(shop).forEach(page -> draftPages.put(page.id, page));

        Map<JsonNode, ShopPage> targets = new LinkedHashMap<>();
        for (JsonNode node : previous.pages()) {
            ShopPage page = draftPages.remove(node.path("pageId").asLong());
            ShopPageSlot slot = ShopState.slot(node);
            if (page == null && slot != null) {
                page = ShopPage.<ShopPage>find("shop = ?1 and slot = ?2", shop, slot).firstResult();
                draftPages.values().remove(page);
            }
            targets.put(node, page);
        }
        // Mandatory pages always exist, so only free pages are left over here.
        draftPages.values().forEach(ShopPage::delete);
        ShopPage.flush();
        // Segments may swap between pages: free them first to pass the unique constraint.
        targets.values().stream().filter(page -> page != null && page.kind == ShopPageKind.FREE)
                .forEach(page -> page.segment = "wiederherstellen-" + page.id);
        ShopPage.flush();

        Instant now = Instant.now();
        targets.forEach((node, page) -> {
            if (page == null) {
                page = new ShopPage();
                page.shop = shop;
                page.kind = ShopPageKind.FREE;
            }
            page.segment = node.path("segment").asText();
            page.menuName = node.path("menuName").asText();
            page.position = node.path("position").asInt();
            page.online = node.path("online").asBoolean();
            page.seoTitle = node.path("seoTitle").isNull() ? null : node.path("seoTitle").asText(null);
            page.seoDescription = node.path("seoDescription").isNull() ? null : node.path("seoDescription").asText(null);
            page.draftContent = ShopState.content(node).toString();
            page.updatedAt = now;
            if (!page.isPersistent()) {
                page.persist();
            }
        });
        ShopTheme theme = pageService.theme(shop);
        theme.draftTheme = previous.theme().toString();
        theme.updatedAt = now;
        ShopPageService.touch(shop);
        ShopEditorService.flush(SHOP_CONFLICT);
        return editorService.pageList(shop, ShopDraftRevision.since(before, shop.draftRevision));
    }

    // Reloaded under a row lock: a draft save raises draftRevision on the same row, so it
    // either committed before (and the revision check sees it) or waits until publication ends.
    PartnerShop lockedShop(Partner partner) {
        PartnerShop shop = shopService.requireEnabled(partner);
        PartnerShop.getEntityManager().refresh(shop, LockModeType.PESSIMISTIC_WRITE);
        return shop;
    }

    // Whole draft as it would go live (Decision 4): limits, unique segments, the design, and
    // every online page strictly (required fields, references, links to online pages,
    // contrast). Offline pages are not public and only need a well-formed draft.
    private void validate(PartnerShop shop) {
        List<ShopPage> pages = ShopPageService.designablePages(shop);
        if (pages.size() > ShopPageService.MAX_PAGES) {
            throw new ApiException(409, "Ein Shop kann höchstens " + ShopPageService.MAX_PAGES + " Seiten haben.");
        }
        if (pages.stream().filter(page -> page.online).count() > ShopPageService.MAX_ONLINE_PAGES) {
            throw new ApiException(409, ShopPageService.ONLINE_LIMIT);
        }
        Set<String> segments = new HashSet<>();
        for (ShopPage page : pages) {
            if (!segments.add(page.segment)) {
                throw new ApiException(409, "Diese Seitenadresse ist im Shop bereits vergeben.");
            }
            if (page.kind == ShopPageKind.MANDATORY && !page.online) {
                throw new ApiException(409, "Pflichtseiten können nicht entfernt werden.");
            }
        }
        JsonNode stored = pageService.parse(pageService.theme(shop).draftTheme);
        ShopThemeValidator.validate(stored);
        // Checked is the effective shop visitors get (shop-permissions): blocks hidden by a locked
        // structure or switched off by the company never block the partner, who cannot see them,
        // and free pages over the company's maximum stay offline. Contrast findings caused only
        // by company values never block either (Decision "mixed locks"): block contrast also
        // depends on the form and on hero images, so those must be company-set as well.
        ShopPermissions permissions = resolver.permissions(shop.partner.company);
        JsonNode theme = resolver.theme(permissions, stored);
        boolean themeOfCompany = permissions.locked(ShopPermissionPoint.COLORS);
        boolean blocksOfCompany = themeOfCompany && permissions.locked(ShopPermissionPoint.LAYOUT)
                && permissions.locked(ShopPermissionPoint.BLOCK_COLORS) && permissions.locked(ShopPermissionPoint.FORM)
                && permissions.locked(ShopPermissionPoint.IMAGES);
        Set<Long> overMaximum = resolver.overMaximum(shop, permissions);
        Map<String, String> placeholders = ShopResolver.placeholders(shop.partner);
        List<String> problems = new ArrayList<>(themeOfCompany ? List.of() : ShopDesignRules.themeBlockers(theme).stream()
                .map(problem -> "Design, " + problem).toList());
        for (ShopPage page : pages) {
            JsonNode content = pageService.parse(page.draftContent);
            ObjectNode effective = JsonNodeFactory.instance.objectNode();
            boolean online = page.online && !overMaximum.contains(page.id);
            try {
                pageService.validateContent(page, content, false);
                if (!online) {
                    continue;
                }
                effective.set("blocks", ShopResolver.fill(
                        resolver.blocks(shop, permissions, page.slot, content.path("blocks")), placeholders));
                pageService.validateContent(page, effective, true);
            } catch (ApiException invalid) {
                throw new ApiException(invalid.getStatus(), "Seite „" + page.menuName + "“: " + invalid.getMessage());
            }
            if (blocksOfCompany) {
                continue;
            }
            ShopDesignRules.blockBlockers(effective, theme)
                    .forEach(problem -> problems.add("Seite „" + page.menuName + "“, " + problem));
        }
        ShopDesignRules.reject(problems, "der Shop");
    }
}
