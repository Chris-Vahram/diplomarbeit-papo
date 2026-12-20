package at.papo.partnerportal.shop;

import at.papo.partnerportal.category.Category;
import at.papo.partnerportal.common.ApiException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

// Pages and theme of a shop draft (shop-pages, shop-theme specs): default creation, limits,
// link rule and assembling the draft into one shop state (unify-shop-publication). Editor
// operations live in ShopEditorService, publication in ShopPublicationService.
@ApplicationScoped
public class ShopPageService {

    public static final int MAX_ONLINE_PAGES = 6;
    public static final int MAX_PAGES = 20;
    static final String ONLINE_LIMIT = "Es können höchstens " + MAX_ONLINE_PAGES + " Seiten gleichzeitig online sein.";

    private static final Pattern SEGMENT = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");
    // Shop routes outside the page model; a free page may not shadow them.
    static final Set<String> RESERVED_SEGMENTS = Set.of("konto");

    @Inject
    ObjectMapper objectMapper;

    @Inject
    ShopCatalogService catalogService;

    @Inject
    ShopTemplateCatalog templateCatalog;

    @Inject
    ShopAssetService assetService;

    // Idempotent: creates the theme, every missing slot page and the first live snapshot.
    // Mandatory pages start online from their default catalogue template; system pages only
    // reserve slot and segment.
    @Transactional
    public void ensureDefaults(PartnerShop shop) {
        Instant now = Instant.now();
        if (ShopTheme.count("shop", shop) == 0) {
            String theme = readTemplate("theme.json").toString();
            ShopThemeValidator.validate(parse(theme));
            ShopTheme entity = new ShopTheme();
            entity.shop = shop;
            entity.draftTheme = theme;
            entity.updatedAt = now;
            entity.persist();
        }
        List<ShopPage> createdMandatory = new ArrayList<>();
        for (ShopPageSlot slot : ShopPageSlot.values()) {
            if (ShopPage.count("shop = ?1 and slot = ?2", shop, slot) > 0) {
                continue;
            }
            ShopPage page = new ShopPage();
            page.shop = shop;
            page.kind = slot.kind;
            page.slot = slot;
            page.segment = slot.segment;
            page.menuName = slot.menuName;
            page.position = slot.ordinal();
            page.updatedAt = now;
            if (slot.kind == ShopPageKind.MANDATORY) {
                String content = templateContent(shop, templateCatalog.find(slot.defaultTemplate, slot)
                        .orElseThrow(() -> new IllegalStateException("Shop template missing: " + slot.defaultTemplate)))
                        .toString();
                page.draftContent = content;
                page.online = true;
                createdMandatory.add(page);
            }
            page.persist();
        }
        // Templates link between pages, so they are checked once all slots exist. Existing
        // pages are left alone: a partner's draft may reference an article disabled since,
        // and that must never break startup or shop creation.
        createdMandatory.forEach(page -> validateContent(page, page.draftContent));
        if (ShopSnapshot.of(shop, ShopSnapshot.Kind.LIVE).isEmpty()) {
            ShopPage.flush();
            ShopSnapshot live = new ShopSnapshot();
            live.shop = shop;
            live.kind = ShopSnapshot.Kind.LIVE;
            live.content = draftState(shop).json().toString();
            live.createdAt = now;
            live.createdBy = "system";
            live.persist();
        }
    }

    // The shop draft as one state in snapshot form: design plus every designable page in
    // navigation order with normalised positions, so a reorder back to the same order is no change.
    public ShopState draftState(PartnerShop shop) {
        ObjectNode state = objectMapper.createObjectNode();
        state.set("theme", parse(theme(shop).draftTheme));
        ArrayNode pages = state.putArray("pages");
        int position = 0;
        for (ShopPage page : designablePages(shop)) {
            ObjectNode node = pages.addObject();
            node.put("pageId", page.id);
            node.put("kind", page.kind.name());
            node.put("slot", page.slot == null ? null : page.slot.name());
            node.put("segment", page.segment);
            node.put("menuName", page.menuName);
            node.put("position", position++);
            node.put("online", page.online);
            node.put("seoTitle", page.seoTitle);
            node.put("seoDescription", page.seoDescription);
            node.set("blocks", parse(page.draftContent).path("blocks"));
        }
        return new ShopState(state);
    }

    public Optional<ShopState> snapshot(PartnerShop shop, ShopSnapshot.Kind kind) {
        return ShopSnapshot.of(shop, kind).map(snapshot -> new ShopState(parse(snapshot.content)));
    }

    // Every shop has a live state from its creation on (ensureDefaults).
    public ShopState live(PartnerShop shop) {
        return snapshot(shop, ShopSnapshot.Kind.LIVE)
                .orElseThrow(() -> new ApiException(404, PartnerShopService.NOT_REACHABLE));
    }

    public static List<ShopPage> designablePages(PartnerShop shop) {
        return ShopPage.list("shop = ?1 and kind <> ?2 order by position, id", shop, ShopPageKind.SYSTEM);
    }

    // Shop-draft version: every draft change of a page or the design raises it (Decision 3).
    // Raised in one SQL statement: two parallel saves must never both end on the same value,
    // otherwise each editor would take the other's change for one it has seen.
    static void touch(PartnerShop shop) {
        Number raised = (Number) PartnerShop.getEntityManager()
                .createNativeQuery("update partner_shop set draftRevision = draftRevision + 1 where id = ?1 returning draftRevision")
                .setParameter(1, shop.id)
                .getSingleResult();
        shop.draftRevision = raised.longValue();
    }

    // Free page as an empty draft; the segment is checked like any page URL.
    @Transactional
    public ShopPage createFreePage(PartnerShop shop, String menuName, String segment) {
        if (designableCount(shop) >= MAX_PAGES) {
            throw new ApiException(409, "Ein Shop kann höchstens " + MAX_PAGES + " Seiten haben.");
        }
        String name = menuName == null ? "" : menuName.strip();
        if (name.isEmpty() || name.length() > ShopPage.MENU_NAME_MAX_LENGTH) {
            throw new ApiException(400, "Der Menüname muss zwischen 1 und "
                    + ShopPage.MENU_NAME_MAX_LENGTH + " Zeichen lang sein.");
        }
        ShopPage page = new ShopPage();
        page.shop = shop;
        page.kind = ShopPageKind.FREE;
        page.segment = requireFreeSegment(shop, segment, null);
        page.menuName = name;
        page.position = nextPosition(shop);
        page.draftContent = "{\"blocks\":[]}";
        page.updatedAt = Instant.now();
        page.persist();
        touch(shop);
        return page;
    }

    // Online/offline in the draft; takes effect with the next publication.
    @Transactional
    public ShopPage setOnline(ShopPage page, boolean online) {
        requireDesignable(page);
        if (online == page.online) {
            return page;
        }
        if (online) {
            if (onlineCount(page.shop) >= MAX_ONLINE_PAGES) {
                throw new ApiException(409, ONLINE_LIMIT);
            }
        } else {
            requireRemovable(page);
            requireNotLinked(page);
        }
        page.online = online;
        page.updatedAt = Instant.now();
        touch(page.shop);
        return page;
    }

    @Transactional
    public void delete(ShopPage page) {
        requireRemovable(page);
        requireNotLinked(page);
        touch(page.shop);
        page.delete();
    }

    public ShopTheme theme(PartnerShop shop) {
        ShopTheme theme = ShopTheme.find("shop", shop).firstResult();
        if (theme == null) {
            throw new ApiException(404, PartnerShopService.NOT_REACHABLE);
        }
        return theme;
    }

    public List<ShopPage> legalPages(PartnerShop shop) {
        return ShopPage.<ShopPage>list("shop = ?1 and kind = ?2 and slot in ?3 order by position", shop,
                ShopPageKind.SYSTEM, List.of(ShopPageSlot.IMPRESSUM, ShopPageSlot.AGB,
                        ShopPageSlot.DATENSCHUTZ, ShopPageSlot.WIDERRUF));
    }

    public JsonNode parse(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (JsonProcessingException exception) {
            throw new ApiException(400, "Ungültiges JSON.");
        }
    }

    void validateContent(ShopPage page, String content) {
        validateContent(page, parse(content), true);
    }

    void validateContent(ShopPage page, JsonNode content, boolean publishing) {
        ShopBlockValidator.validatePage(content, page.slot, references(page.shop), publishing);
    }

    ShopBlockReferences references(PartnerShop shop) {
        return new ShopBlockReferences() {
            @Override
            public boolean isOwnAsset(long assetId) {
                return ShopAsset.count("id = ?1 and shop = ?2", assetId, shop) > 0;
            }

            @Override
            public boolean isTemplateImage(String name) {
                return templateCatalog.image(name).isPresent();
            }

            @Override
            public boolean categoryExists(long categoryId) {
                // Only categories of the shop partner's own company (add-company-tenancy).
                return Category.count("id = ?1 and company = ?2", categoryId, shop.partner.company) > 0;
            }

            @Override
            public boolean isCatalogueArticle(long articleId) {
                return catalogService.isCatalogueArticle(shop.partner, articleId);
            }

            // Only designable pages online in the draft with their own URL; checked again on
            // publication over the whole draft.
            @Override
            public boolean isLinkablePage(String segment) {
                return ShopPage.count("shop = ?1 and segment = ?2 and online = true and kind <> ?3 "
                        + "and (slot is null or slot <> ?4)", shop, segment, ShopPageKind.SYSTEM,
                        ShopPageSlot.ARTICLE_DETAIL) > 0;
            }
        };
    }

    // A button in the draft of another page must never point to a page that disappears or
    // changes its address (shop-builder "Linked page keeps its address").
    void requireNotLinked(ShopPage page) {
        if (!page.online) {
            return;
        }
        List<String> linking = designablePages(page.shop).stream()
                .filter(other -> !other.id.equals(page.id) && ShopBlockContent
                        .values(parse(other.draftContent), ShopBlockField.Kind.SEGMENT).stream()
                        .anyMatch(value -> value.asText().equals(page.segment)))
                .map(other -> other.menuName)
                .toList();
        if (!linking.isEmpty()) {
            throw new ApiException(409, "Auf diese Seite verlinkt noch: " + String.join(", ", linking)
                    + ". Bitte dort zuerst den Link ändern.");
        }
    }

    private void requireDesignable(ShopPage page) {
        if (!page.kind.designable()) {
            throw new ApiException(409, "Systemseiten sind nicht gestaltbar.");
        }
    }

    private void requireRemovable(ShopPage page) {
        if (page.kind != ShopPageKind.FREE) {
            throw new ApiException(409, "Pflichtseiten können nicht entfernt werden.");
        }
    }

    // self = the page being renamed, so keeping its own segment is not a collision.
    String requireFreeSegment(PartnerShop shop, String input, ShopPage self) {
        String segment = input == null ? "" : input.strip();
        if (segment.isEmpty() || segment.length() > ShopPage.SEGMENT_MAX_LENGTH || !SEGMENT.matcher(segment).matches()) {
            throw new ApiException(400, "Die Seitenadresse darf nur Kleinbuchstaben a–z, Ziffern und einzelne "
                    + "Bindestriche enthalten.");
        }
        // System routes without a ShopPage of their own (add-shop-customer-accounts: "konto").
        if (RESERVED_SEGMENTS.contains(segment)) {
            throw new ApiException(409, "Diese Seitenadresse ist im Shop bereits vergeben.");
        }
        if (ShopPage.count("shop = ?1 and segment = ?2 and id <> ?3", shop, segment,
                self == null ? -1L : self.id) > 0) {
            throw new ApiException(409, "Diese Seitenadresse ist im Shop bereits vergeben.");
        }
        return segment;
    }

    long designableCount(PartnerShop shop) {
        return ShopPage.count("shop = ?1 and kind <> ?2", shop, ShopPageKind.SYSTEM);
    }

    long onlineCount(PartnerShop shop) {
        return ShopPage.count("shop = ?1 and kind <> ?2 and online = true", shop, ShopPageKind.SYSTEM);
    }

    int nextPosition(PartnerShop shop) {
        Integer max = ShopPage.getEntityManager()
                .createQuery("select max(p.position) from ShopPage p where p.shop = ?1", Integer.class)
                .setParameter(1, shop).getSingleResult();
        return max == null ? 0 : max + 1;
    }

    JsonNode readTemplate(String file) {
        try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(ShopTemplateCatalog.DIR + file)) {
            if (in == null) {
                throw new IllegalStateException("Shop template missing: " + file);
            }
            return objectMapper.readTree(in);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    // Template as page content of this shop: fresh block ids, and its bundled sample photos
    // copied into the shop's own images (once per shop), so the page only references own assets.
    JsonNode templateContent(PartnerShop shop, ShopTemplate template) {
        JsonNode content = withBlockIds(template.content());
        for (JsonNode block : content.path("blocks")) {
            JsonNode imageId = block.path("config").get("imageId");
            if (imageId != null && imageId.asText("").startsWith(ShopTemplateCatalog.IMAGE_PREFIX)) {
                ShopTemplateImage image = templateCatalog
                        .image(imageId.asText().substring(ShopTemplateCatalog.IMAGE_PREFIX.length())).orElseThrow();
                ((ObjectNode) block.get("config")).put("imageId",
                        assetService.sampleAsset(shop, image, templateCatalog.imageBytes(image)));
            }
        }
        return content;
    }

    // Template blocks carry no ids; every created page gets fresh ones for editor addressing.
    static JsonNode withBlockIds(JsonNode template) {
        JsonNode content = template.deepCopy();
        for (JsonNode block : content.path("blocks")) {
            ((ObjectNode) block).put("id", UUID.randomUUID().toString());
        }
        return content;
    }
}
