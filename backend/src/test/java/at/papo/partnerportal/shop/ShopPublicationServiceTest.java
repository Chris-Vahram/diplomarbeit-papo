package at.papo.partnerportal.shop;

import at.papo.partnerportal.business.BusinessTaxIdentifier;
import at.papo.partnerportal.business.BusinessTaxIdentifierType;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.support.TestCompanies;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// shop-publication spec: whole-shop publication, immutable snapshots, revision check,
// loading the previous state and validation of the whole draft.
@QuarkusTest
class ShopPublicationServiceTest {

    @Inject
    ShopEditorService editorService;

    @Inject
    ShopPublicationService publicationService;

    @Inject
    ShopPageService pageService;

    @Inject
    PartnerShopService shopService;

    @Inject
    ObjectMapper json;

    @Inject
    ShopPublicationMigrationService migration;

    private long createPartner() {
        return QuarkusTransaction.requiringNew().call(() -> {
            Partner partner = new Partner();
            partner.company = TestCompanies.one();
            partner.partnerNumber = "PUB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            partner.companyName = "Veröffentlichung " + partner.partnerNumber;
            partner.commissionPercent = new BigDecimal("10.00");
            partner.address = new Address("Teststraße 1", "4020", "Linz", "Österreich");
            partner.taxIdentifier = new BusinessTaxIdentifier("AT", BusinessTaxIdentifierType.VAT_ID, "ATU12345675");
            partner.persist();
            // Shops exist only after enablement (add-shop-enablement).
            shopService.enableInTransaction(partner.id, null, "test");
            return partner.id;
        });
    }

    private static <T> T tx(Callable<T> action) {
        return QuarkusTransaction.requiringNew().call(action);
    }

    private static String rejection(Callable<?> action) {
        RuntimeException thrown = assertThrows(RuntimeException.class, () -> tx(action));
        for (Throwable cause = thrown; cause != null; cause = cause.getCause()) {
            if (cause instanceof ApiException api) {
                return api.getMessage();
            }
        }
        throw new AssertionError("Expected ApiException", thrown);
    }

    private static Partner partner(long id) {
        return Partner.findById(id);
    }

    private ShopPageDto pageBySegment(long partnerId, String segment) {
        return tx(() -> editorService.pages(partner(partnerId)).pages().stream()
                .filter(page -> page.segment().equals(segment)).findFirst().orElseThrow());
    }

    private static String block(String type, String config) {
        return "{\"id\":\"" + UUID.randomUUID() + "\",\"type\":\"" + type + "\",\"config\":" + config + "}";
    }

    private ShopPageDto saveDraft(long partnerId, ShopPageDto page, String blocks) throws Exception {
        JsonNode draft = json.readTree("{\"blocks\":[" + blocks + "]}");
        return tx(() -> editorService.saveDraft(partner(partnerId), page.id(),
                new ShopEditorRequests.Draft(draft, page.version())));
    }

    private ShopThemeDto savePrimary(long partnerId, String key, String colour) {
        ShopThemeDto theme = tx(() -> editorService.theme(partner(partnerId)));
        ObjectNode draft = theme.draft().deepCopy();
        ((ObjectNode) draft.get("colors")).put(key, colour);
        return tx(() -> editorService.saveThemeDraft(partner(partnerId),
                new ShopEditorRequests.ThemeDraft(draft, theme.version())));
    }

    private long revision(long partnerId) {
        return tx(() -> editorService.pages(partner(partnerId)).draftRevision());
    }

    private ShopPageListDto publish(long partnerId) {
        long revision = revision(partnerId);
        return tx(() -> publicationService.publish(partner(partnerId), revision));
    }

    // The shop and its first live state are created on first access.
    private String snapshot(long partnerId, ShopSnapshot.Kind kind) {
        tx(() -> TestShops.enabled(shopService, partner(partnerId)));
        return tx(() -> ShopSnapshot.<ShopSnapshot>find("shop.partner.id = ?1 and kind = ?2", partnerId, kind)
                .firstResultOptional().map(snapshot -> snapshot.content).orElse(null));
    }

    private ShopState live(long partnerId) {
        return tx(() -> pageService.live(TestShops.enabled(shopService, partner(partnerId))));
    }

    // Two saves that both started from the same revision must end on different values, and
    // the later one must not claim to follow the start value (Decision 3).
    @Test
    void parallelDraftSavesRaiseTheRevisionTwice() throws Exception {
        long partnerId = createPartner();
        ShopPageDto home = pageBySegment(partnerId, "startseite");
        ShopThemeDto theme = tx(() -> editorService.theme(partner(partnerId)));
        long start = revision(partnerId);
        JsonNode draft = json.readTree("{\"blocks\":[" + block("heading-text", "{\"heading\":\"Parallel\"}") + "]}");
        ObjectNode themeDraft = theme.draft().deepCopy();
        ((ObjectNode) themeDraft.get("colors")).put("primary", "#2A2A6A");
        CyclicBarrier bothRead = new CyclicBarrier(2);

        CompletableFuture<ShopDraftRevision> pageSave = CompletableFuture.supplyAsync(() -> tx(() -> {
            TestShops.enabled(shopService, partner(partnerId));
            bothRead.await(10, TimeUnit.SECONDS);
            return editorService.saveDraft(partner(partnerId), home.id(),
                    new ShopEditorRequests.Draft(draft, home.version())).revision();
        }));
        CompletableFuture<ShopDraftRevision> themeSave = CompletableFuture.supplyAsync(() -> tx(() -> {
            TestShops.enabled(shopService, partner(partnerId));
            bothRead.await(10, TimeUnit.SECONDS);
            return editorService.saveThemeDraft(partner(partnerId),
                    new ShopEditorRequests.ThemeDraft(themeDraft, theme.version())).revision();
        }));
        ShopDraftRevision first = pageSave.get(30, TimeUnit.SECONDS);
        ShopDraftRevision second = themeSave.get(30, TimeUnit.SECONDS);

        assertEquals(start + 2, revision(partnerId));
        assertNotEquals(first.after(), second.after());
        assertEquals(1, first.after() - first.before());
        assertEquals(1, second.after() - second.before());
        // Exactly one of them starts at the value both had read.
        assertTrue(first.before() == start ^ second.before() == start);
    }

    // Migration Plan: a database from before this change still has the per-page published
    // columns. They are dropped, and the shop restarts from the defaults instead of putting
    // its old, never published draft live.
    @Test
    void legacyPublishedColumnsResetTheShopsOnce() throws Exception {
        long partnerId = createPartner();
        ShopPageDto home = pageBySegment(partnerId, "startseite");
        saveDraft(partnerId, home, block("heading-text", "{\"heading\":\"Nie veröffentlicht\"}"));
        tx(() -> ShopTheme.getEntityManager().createNativeQuery(
                "alter table shop_theme add column publishedTheme jsonb not null default '{}'").executeUpdate());

        assertTrue(tx(() -> migration.resetLegacyShops()));
        tx(() -> {
            PartnerShop.<PartnerShop>listAll().forEach(pageService::ensureDefaults);
            return null;
        });

        assertFalse(tx(() -> migration.resetLegacyShops()));
        assertFalse(snapshot(partnerId, ShopSnapshot.Kind.LIVE).contains("Nie veröffentlicht"));
        assertFalse(pageBySegment(partnerId, "startseite").id() == home.id());
        assertFalse(tx(() -> editorService.pages(partner(partnerId))).draftChanged());
    }

    @Test
    void pagesDesignAndMetadataGoLiveTogether() throws Exception {
        long partnerId = createPartner();
        String initial = snapshot(partnerId, ShopSnapshot.Kind.LIVE);
        ShopPageDto home = pageBySegment(partnerId, "startseite");
        saveDraft(partnerId, home, block("heading-text", "{\"heading\":\"Neu\",\"colors\":{\"primary\":\"#0A5C36\"}}"));
        savePrimary(partnerId, "primary", "#2A2A6A");
        ShopPageDetailDto free = tx(() -> editorService.createPage(partner(partnerId),
                new ShopEditorRequests.CreatePage("Aktionen", "aktionen", "seite-kontakt")));
        tx(() -> editorService.setOnline(partner(partnerId), free.page().id(),
                new ShopEditorRequests.Online(true, free.page().version())));
        ShopPageDto renamed = pageBySegment(partnerId, "artikel");
        tx(() -> editorService.updateSettings(partner(partnerId), renamed.id(),
                new ShopEditorRequests.PageSettings("Sortiment", null, null, null, renamed.version())));

        // Nothing of the draft is live yet.
        assertTrue(tx(() -> editorService.pages(partner(partnerId))).draftChanged());
        assertEquals(initial, snapshot(partnerId, ShopSnapshot.Kind.LIVE));

        ShopPageListDto published = publish(partnerId);
        assertFalse(published.draftChanged());
        assertTrue(published.restorable());
        assertEquals(initial, snapshot(partnerId, ShopSnapshot.Kind.PREVIOUS));
        ShopState live = live(partnerId);
        assertEquals("#2A2A6A", live.theme().at("/colors/primary").asText());
        assertEquals("Neu", live.onlinePage("startseite").orElseThrow().at("/blocks/0/config/heading").asText());
        // Block overrides are kept next to the new theme (shop-theme spec).
        assertEquals("#0A5C36", live.onlinePage("startseite").orElseThrow().at("/blocks/0/config/colors/primary").asText());
        assertEquals(List.of("Startseite", "Sortiment", "Aktionen"),
                live.navigation().stream().map(page -> page.path("menuName").asText()).toList());
    }

    @Test
    void liveSnapshotIsImmutableAndChangesAreIndicated() throws Exception {
        long partnerId = createPartner();
        ShopPageDto home = pageBySegment(partnerId, "startseite");
        ShopPageDto saved = saveDraft(partnerId, home, block("heading-text", "{\"heading\":\"Eins\"}"));
        publish(partnerId);
        String live = snapshot(partnerId, ShopSnapshot.Kind.LIVE);
        assertFalse(tx(() -> editorService.pages(partner(partnerId))).draftChanged());
        assertFalse(tx(() -> shopService.toDto(TestShops.enabled(shopService, partner(partnerId)))).draftChanged());

        saveDraft(partnerId, saved, block("heading-text", "{\"heading\":\"Zwei\"}"));
        assertEquals(live, snapshot(partnerId, ShopSnapshot.Kind.LIVE));
        assertTrue(tx(() -> editorService.pages(partner(partnerId))).draftChanged());
        // "Mein Webshop" shows the same indicator.
        assertTrue(tx(() -> shopService.toDto(TestShops.enabled(shopService, partner(partnerId)))).draftChanged());
    }

    @Test
    void unchangedDraftIsRefusedAndKeepsThePreviousState() {
        long partnerId = createPartner();
        assertEquals(ShopPublicationService.NO_CHANGES, rejection(() -> publicationService.publish(partner(partnerId),
                revision(partnerId))));
        assertEquals(null, snapshot(partnerId, ShopSnapshot.Kind.PREVIOUS));
    }

    @Test
    void publicationNeedsTheCurrentShopDraftVersion() throws Exception {
        long partnerId = createPartner();
        long loaded = revision(partnerId);
        // A second tab saves the Startseite after the first tab loaded the shop.
        ShopPageDto home = pageBySegment(partnerId, "startseite");
        ShopPageDto other = saveDraft(partnerId, home, block("heading-text", "{\"heading\":\"Anderer Tab\"}"));
        assertEquals(loaded + 1, other.revision().after());

        String live = snapshot(partnerId, ShopSnapshot.Kind.LIVE);
        assertEquals(ShopPublicationService.SHOP_CONFLICT,
                rejection(() -> publicationService.publish(partner(partnerId), loaded)));
        assertEquals("Die Versionsangabe fehlt. Bitte die Seite neu laden.",
                rejection(() -> publicationService.publish(partner(partnerId), null)));
        assertEquals(live, snapshot(partnerId, ShopSnapshot.Kind.LIVE));

        // Two tabs on different pages do not block each other's saves.
        ShopPageDto articles = pageBySegment(partnerId, "artikel");
        tx(() -> editorService.updateSettings(partner(partnerId), articles.id(),
                new ShopEditorRequests.PageSettings("Alles", null, null, null, articles.version())));
        saveDraft(partnerId, other, block("heading-text", "{\"heading\":\"Weiter\"}"));
    }

    @Test
    void previousStateIsLoadedIntoTheDraftOnly() throws Exception {
        long partnerId = createPartner();
        assertEquals(ShopPublicationService.NO_PREVIOUS, rejection(() -> publicationService.restore(partner(partnerId))));

        // State A: a free page "Team" online, linked from the Startseite.
        ShopPageDetailDto team = tx(() -> editorService.createPage(partner(partnerId),
                new ShopEditorRequests.CreatePage("Team", "team", "seite-ueber-uns")));
        tx(() -> editorService.setOnline(partner(partnerId), team.page().id(),
                new ShopEditorRequests.Online(true, team.page().version())));
        ShopPageDto home = pageBySegment(partnerId, "startseite");
        ShopPageDto linked = saveDraft(partnerId, home,
                block("hero", "{\"title\":\"A\",\"buttonLabel\":\"Team\",\"buttonPage\":\"team\"}"));
        publish(partnerId);
        String stateA = snapshot(partnerId, ShopSnapshot.Kind.LIVE);

        // State B: Team deleted, another page "Neu" added, design changed.
        saveDraft(partnerId, linked, block("heading-text", "{\"heading\":\"B\"}"));
        tx(() -> editorService.delete(partner(partnerId), team.page().id()));
        tx(() -> editorService.createPage(partner(partnerId), new ShopEditorRequests.CreatePage("Neu", "neu", null)));
        savePrimary(partnerId, "primary", "#2A2A6A");
        publish(partnerId);
        String stateB = snapshot(partnerId, ShopSnapshot.Kind.LIVE);

        ShopPageListDto restored = tx(() -> publicationService.restore(partner(partnerId)));
        assertEquals(restored.revision().before() + 1, restored.revision().after());
        // The live shop is unchanged; the draft equals state A again (Team back with a new id).
        assertEquals(stateB, snapshot(partnerId, ShopSnapshot.Kind.LIVE));
        assertEquals(stateA, snapshot(partnerId, ShopSnapshot.Kind.PREVIOUS));
        assertTrue(restored.draftChanged());
        assertEquals(List.of("startseite", "artikel", "artikeldetail", "team"),
                restored.pages().stream().map(ShopPageDto::segment).toList());
        assertTrue(tx(() -> pageService.draftState(TestShops.enabled(shopService, partner(partnerId))))
                .sameAs(new ShopState(json.readTree(stateA))));

        // Publishing the loaded state makes it live again.
        publish(partnerId);
        assertTrue(live(partnerId).sameAs(new ShopState(json.readTree(stateA))));
    }

    @Test
    void wholeDraftIsValidatedAndNamesThePage() throws Exception {
        long partnerId = createPartner();
        String live = snapshot(partnerId, ShopSnapshot.Kind.LIVE);

        // Contrast blocker on a free page.
        ShopPageDetailDto free = tx(() -> editorService.createPage(partner(partnerId),
                new ShopEditorRequests.CreatePage("Aktionen", "aktionen", null)));
        ShopPageDto online = tx(() -> editorService.setOnline(partner(partnerId), free.page().id(),
                new ShopEditorRequests.Online(true, free.page().version())));
        ShopPageDto grey = saveDraft(partnerId, online,
                block("heading-text", "{\"heading\":\"Hallo\",\"background\":\"surface\",\"colors\":{\"text\":\"#BBBBBB\"}}"));
        String blocker = rejection(() -> publicationService.publish(partner(partnerId), grey.revision().after()));
        assertTrue(blocker.startsWith("Text ist kaum lesbar, deshalb kann der Shop nicht veröffentlicht werden."), blocker);
        assertTrue(blocker.contains("Seite „Aktionen“, Abschnitt 1"), blocker);

        // Link to a page that is offline in the draft.
        ShopPageDto fixed = saveDraft(partnerId, grey,
                block("hero", "{\"title\":\"Hallo\",\"buttonLabel\":\"Los\",\"buttonPage\":\"entwurf\"}"));
        tx(() -> editorService.createPage(partner(partnerId), new ShopEditorRequests.CreatePage("Entwurf", "entwurf", null)));
        String link = rejection(() -> publicationService.publish(partner(partnerId), revision(partnerId)));
        assertTrue(link.startsWith("Seite „Aktionen“: ") && link.contains("verlinkte Seite"), link);

        // Missing required block on a mandatory page.
        saveDraft(partnerId, fixed, block("heading-text", "{\"heading\":\"Gut\"}"));
        long detailId = pageBySegment(partnerId, "artikeldetail").id();
        String original = tx(() -> {
            ShopPage page = ShopPage.findById(detailId);
            String content = page.draftContent;
            page.draftContent = "{\"blocks\":[]}";
            return content;
        });
        assertEquals("Seite „Artikeldetail“: Die Seite Artikeldetail braucht genau einen Block „Artikeldetail“.",
                rejection(() -> publicationService.publish(partner(partnerId), revision(partnerId))));
        tx(() -> {
            ShopPage.<ShopPage>findById(detailId).draftContent = original;
            return null;
        });

        // Unreadable design.
        savePrimary(partnerId, "text", "#DDDDDD");
        String design = rejection(() -> publicationService.publish(partner(partnerId), revision(partnerId)));
        assertTrue(design.contains("Design, Text auf dem Seitenhintergrund: Kontrast"), design);

        assertEquals(live, snapshot(partnerId, ShopSnapshot.Kind.LIVE));
        assertEquals(null, snapshot(partnerId, ShopSnapshot.Kind.PREVIOUS));
    }

    @Test
    void offlinePagesMayHoldUnfinishedDrafts() throws Exception {
        long partnerId = createPartner();
        ShopPageDetailDto free = tx(() -> editorService.createPage(partner(partnerId),
                new ShopEditorRequests.CreatePage("Später", "spaeter", null)));
        // Half-filled block: valid as draft, not yet publishable on an online page.
        saveDraft(partnerId, free.page(), block("hero", "{}"));
        ShopPageListDto published = publish(partnerId);
        assertFalse(published.draftChanged());
        assertFalse(live(partnerId).onlinePage("spaeter").isPresent());
    }
}
