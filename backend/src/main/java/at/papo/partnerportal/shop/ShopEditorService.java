package at.papo.partnerportal.shop;

import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.partner.Partner;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.OptimisticLockException;
import jakarta.transaction.Transactional;
import org.hibernate.StaleStateException;

import java.time.Instant;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

// "Mein Webshop" editor (shop-builder spec): page management, whole-page draft saves with
// version check and the theme draft. Everything here changes only the shop draft and raises
// its revision; publication lives in ShopPublicationService (unify-shop-publication).
// Every operation resolves the shop from the authenticated partner; page ids of other shops
// are answered like unknown ones.
@ApplicationScoped
public class ShopEditorService {

    static final String PAGE_CONFLICT = "Diese Seite wurde inzwischen geändert. Bitte neu laden.";
    static final String THEME_CONFLICT = "Das Design wurde inzwischen geändert. Bitte neu laden.";

    @Inject
    PartnerShopService shopService;

    @Inject
    ShopPageService pageService;

    @Inject
    ShopTemplateCatalog templateCatalog;

    @Inject
    ShopPublicationService publicationService;

    public ShopPageListDto pages(Partner partner) {
        return pageList(shopService.requireEnabled(partner), null);
    }

    public ShopPageDetailDto page(Partner partner, long pageId) {
        return detail(designablePage(shopService.requireEnabled(partner), pageId), null);
    }

    @Transactional
    public ShopPageDetailDto createPage(Partner partner, ShopEditorRequests.CreatePage request) {
        PartnerShop shop = shopService.requireEnabled(partner);
        long before = shop.draftRevision;
        // "leer" (or nothing) is the empty page; anything else must be a free-page catalogue template.
        String templateId = request.template() == null || request.template().isBlank() ? "leer" : request.template();
        ShopTemplate template = templateId.equals("leer") ? null : templateCatalog.find(templateId, null)
                .orElseThrow(() -> new ApiException(400, "Diese Vorlage gibt es nicht."));
        ShopPage page = pageService.createFreePage(shop, request.menuName(), request.segment());
        if (template != null) {
            JsonNode content = pageService.templateContent(shop, template);
            pageService.validateContent(page, content, false);
            page.draftContent = content.toString();
        }
        flush(PAGE_CONFLICT);
        return detail(page, ShopDraftRevision.since(before, shop.draftRevision));
    }

    // Mandatory pages keep their fixed address (the public routes rely on it); their menu
    // name and SEO fields are editable like those of free pages.
    @Transactional
    public ShopPageDto updateSettings(Partner partner, long pageId, ShopEditorRequests.PageSettings request) {
        ShopPage page = designablePage(shopService.requireEnabled(partner), pageId);
        requireVersion(page.version, request.version(), PAGE_CONFLICT);
        long before = page.shop.draftRevision;
        String menuName = request.menuName() == null ? "" : request.menuName().strip();
        if (menuName.isEmpty() || menuName.length() > ShopPage.MENU_NAME_MAX_LENGTH) {
            throw new ApiException(400, "Der Menüname muss zwischen 1 und "
                    + ShopPage.MENU_NAME_MAX_LENGTH + " Zeichen lang sein.");
        }
        String segment = request.segment() == null ? page.segment : request.segment().strip();
        if (!segment.equals(page.segment)) {
            if (page.kind != ShopPageKind.FREE) {
                throw new ApiException(409, "Die Adresse einer Pflichtseite kann nicht geändert werden.");
            }
            pageService.requireNotLinked(page);
            segment = pageService.requireFreeSegment(page.shop, segment, page);
        }
        String seoTitle = optional(request.seoTitle(), ShopPage.SEO_TITLE_MAX_LENGTH, "Der SEO-Titel");
        String seoDescription = optional(request.seoDescription(), ShopPage.SEO_DESCRIPTION_MAX_LENGTH,
                "Die SEO-Beschreibung");
        if (!segment.equals(page.segment) || !menuName.equals(page.menuName)
                || !Objects.equals(seoTitle, page.seoTitle) || !Objects.equals(seoDescription, page.seoDescription)) {
            page.segment = segment;
            page.menuName = menuName;
            page.seoTitle = seoTitle;
            page.seoDescription = seoDescription;
            page.updatedAt = Instant.now();
            ShopPageService.touch(page.shop);
        }
        flush(PAGE_CONFLICT);
        return ShopPageDto.from(page, ShopDraftRevision.since(before, page.shop.draftRevision));
    }

    // Online/offline of a free page in the draft (shop-builder "Page management").
    @Transactional
    public ShopPageDto setOnline(Partner partner, long pageId, ShopEditorRequests.Online request) {
        ShopPage page = designablePage(shopService.requireEnabled(partner), pageId);
        requireVersion(page.version, request.version(), PAGE_CONFLICT);
        if (request.online() == null) {
            throw new ApiException(400, "Bitte angeben, ob die Seite online sein soll.");
        }
        long before = page.shop.draftRevision;
        pageService.setOnline(page, request.online());
        flush(PAGE_CONFLICT);
        return ShopPageDto.from(page, ShopDraftRevision.since(before, page.shop.draftRevision));
    }

    // Autosave target: lenient validation, so half-filled blocks are kept (publish checks all).
    @Transactional
    public ShopPageDto saveDraft(Partner partner, long pageId, ShopEditorRequests.Draft request) {
        ShopPage page = designablePage(shopService.requireEnabled(partner), pageId);
        requireVersion(page.version, request.version(), PAGE_CONFLICT);
        pageService.validateContent(page, request.content(), false);
        long before = page.shop.draftRevision;
        // Compared as JSON: jsonb normalises key order, so the stored string differs from the request.
        if (!request.content().equals(pageService.parse(page.draftContent))) {
            page.draftContent = request.content().toString();
            page.updatedAt = Instant.now();
            ShopPageService.touch(page.shop);
        }
        flush(PAGE_CONFLICT);
        return ShopPageDto.from(page, ShopDraftRevision.since(before, page.shop.draftRevision));
    }

    @Transactional
    public ShopPageListDto delete(Partner partner, long pageId) {
        PartnerShop shop = shopService.requireEnabled(partner);
        long before = shop.draftRevision;
        pageService.delete(designablePage(shop, pageId));
        flush(PAGE_CONFLICT);
        return pageList(shop, ShopDraftRevision.since(before, shop.draftRevision));
    }

    // pageIds = every designable page of the shop in the new navigation order.
    @Transactional
    public ShopPageListDto reorder(Partner partner, ShopEditorRequests.PageOrder request) {
        PartnerShop shop = shopService.requireEnabled(partner);
        long before = shop.draftRevision;
        List<ShopPage> pages = designablePages(shop);
        List<Long> ids = request.pageIds() == null ? List.of() : request.pageIds();
        if (ids.size() != pages.size() || !new HashSet<>(ids).equals(new HashSet<>(pages.stream().map(page -> page.id).toList()))) {
            throw new ApiException(409, "Die Seitenliste ist nicht mehr aktuell. Bitte neu laden.");
        }
        if (!ids.equals(pages.stream().map(page -> page.id).toList())) {
            for (ShopPage page : pages) {
                page.position = ids.indexOf(page.id);
            }
            ShopPageService.touch(shop);
        }
        flush(PAGE_CONFLICT);
        return pageList(shop, ShopDraftRevision.since(before, shop.draftRevision));
    }

    public ShopThemeDto theme(Partner partner) {
        return themeDto(pageService.theme(shopService.requireEnabled(partner)), null);
    }

    @Transactional
    public ShopThemeDto saveThemeDraft(Partner partner, ShopEditorRequests.ThemeDraft request) {
        ShopTheme theme = pageService.theme(shopService.requireEnabled(partner));
        requireVersion(theme.version, request.version(), THEME_CONFLICT);
        ShopThemeValidator.validate(request.theme());
        long before = theme.shop.draftRevision;
        if (!request.theme().equals(pageService.parse(theme.draftTheme))) {
            theme.draftTheme = request.theme().toString();
            theme.updatedAt = Instant.now();
            ShopPageService.touch(theme.shop);
        }
        flush(THEME_CONFLICT);
        return themeDto(theme, ShopDraftRevision.since(before, theme.shop.draftRevision));
    }

    ShopPageListDto pageList(PartnerShop shop, ShopDraftRevision revision) {
        return new ShopPageListDto(designablePages(shop).stream().map(ShopPageDto::from).toList(),
                pageService.onlineCount(shop), ShopPageService.MAX_ONLINE_PAGES,
                pageService.designableCount(shop), ShopPageService.MAX_PAGES, setupNeeded(shop),
                shop.draftRevision, publicationService.draftChanged(shop), publicationService.restorable(shop),
                revision);
    }

    // First-time setup (shop-templates spec): a style sets the three mandatory pages from its
    // "<page>-<style>" templates and the design from the Startseite template's theme, in the
    // draft only; the live shop stays as it is. Only possible while setupNeeded.
    @Transactional
    public ShopPageListDto setup(Partner partner, ShopEditorRequests.Setup request) {
        PartnerShop shop = shopService.requireEnabled(partner);
        if (!setupNeeded(shop)) {
            throw new ApiException(409, "Der Shop ist bereits eingerichtet.");
        }
        long before = shop.draftRevision;
        String style = request.style();
        if (style != null && !style.isBlank()) {
            Instant now = Instant.now();
            Map<ShopPage, ShopTemplate> chosen = new LinkedHashMap<>();
            for (ShopPage page : ShopPage.<ShopPage>list("shop = ?1 and kind = ?2", shop, ShopPageKind.MANDATORY)) {
                chosen.put(page, templateCatalog.find(page.slot.segment + "-" + style, page.slot)
                        .orElseThrow(() -> new ApiException(400, "Diesen Stil gibt es nicht.")));
            }
            chosen.forEach((page, template) -> {
                String content = pageService.templateContent(shop, template).toString();
                pageService.validateContent(page, content);
                page.draftContent = content;
                page.updatedAt = now;
            });
            JsonNode suggestion = templateCatalog.find(ShopPageSlot.HOME.segment + "-" + style, ShopPageSlot.HOME)
                    .map(ShopTemplate::theme).orElse(null);
            if (suggestion != null) {
                ShopTheme theme = pageService.theme(shop);
                theme.draftTheme = suggestion.toString();
                theme.updatedAt = now;
            }
            ShopPageService.touch(shop);
        }
        shop.setupAt = Instant.now();
        flush(PAGE_CONFLICT);
        return pageList(shop, ShopDraftRevision.since(before, shop.draftRevision));
    }

    // Template as page content of this shop: fresh block ids, sample photos copied into the
    // shop's own images (the editor's template picker applies it as a draft).
    @Transactional
    public ShopTemplateContentDto templateContent(Partner partner, String templateId) {
        PartnerShop shop = shopService.requireEnabled(partner);
        ShopTemplate template = templateCatalog.all().stream().filter(candidate -> candidate.id().equals(templateId))
                .findFirst().orElseThrow(() -> new ApiException(404, "Diese Vorlage gibt es nicht."));
        return new ShopTemplateContentDto(pageService.templateContent(shop, template).get("blocks"), template.theme());
    }

    // Not set up yet: no recorded answer and nothing edited so far, so shops built before the
    // setup existed never get it.
    private static boolean setupNeeded(PartnerShop shop) {
        return shop.setupAt == null
                && ShopPage.count("shop = ?1 and (version > 0 or kind = ?2)", shop, ShopPageKind.FREE) == 0
                && ShopTheme.count("shop = ?1 and version > 0", shop) == 0;
    }

    private ShopPageDetailDto detail(ShopPage page, ShopDraftRevision revision) {
        return new ShopPageDetailDto(ShopPageDto.from(page), pageService.parse(page.draftContent), revision);
    }

    private ShopThemeDto themeDto(ShopTheme theme, ShopDraftRevision revision) {
        List<ShopThemeDto.Font> fonts = Arrays.stream(ShopFont.values())
                .map(font -> new ShopThemeDto.Font(font.id, font.family)).toList();
        return new ShopThemeDto(pageService.parse(theme.draftTheme), theme.version, fonts, revision);
    }

    private static List<ShopPage> designablePages(PartnerShop shop) {
        return ShopPageService.designablePages(shop);
    }

    private static ShopPage designablePage(PartnerShop shop, long pageId) {
        ShopPage page = ShopPage.<ShopPage>find("id = ?1 and shop = ?2 and kind <> ?3", pageId, shop,
                ShopPageKind.SYSTEM).firstResult();
        if (page == null) {
            throw new ApiException(404, "Diese Seite gibt es nicht.");
        }
        return page;
    }

    // A missing version would silently match a never-saved page (version 0), so it is refused.
    private static void requireVersion(long stored, Long sent, String message) {
        if (sent == null) {
            throw new ApiException(400, "Die Versionsangabe fehlt. Bitte die Seite neu laden.");
        }
        if (stored != sent) {
            throw new ApiException(409, message);
        }
    }

    // Flushes now so the new version goes into the response, and so a save that raced past
    // requireVersion surfaces as the same 409 instead of a failed commit.
    static void flush(String conflictMessage) {
        try {
            ShopPage.flush();
        } catch (OptimisticLockException | StaleStateException exception) {
            throw new ApiException(409, conflictMessage);
        }
    }

    private static String optional(String value, int maxLength, String label) {
        String text = value == null ? "" : value.strip();
        if (text.length() > maxLength) {
            throw new ApiException(400, label + " darf höchstens " + maxLength + " Zeichen lang sein.");
        }
        return text.isEmpty() ? null : text;
    }
}
