package at.papo.partnerportal.shop;

import at.papo.partnerportal.business.BusinessTaxIdentifier;
import at.papo.partnerportal.business.BusinessTaxIdentifierType;
import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.support.TestCompanies;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

import static at.papo.partnerportal.shop.ShopPermissionPolicy.Mode;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// shop-permissions spec end to end on the services: presets, server enforcement against a
// manipulated save, lock and unlock without loss, placeholders, maximum of free pages, review
// classification and tenant separation. Settings of company 1 are reset after every test.
@QuarkusTest
class ShopPermissionsServiceTest {

    @Inject
    ShopEditorService editorService;

    @Inject
    ShopSettingsService settingsService;

    @Inject
    PartnerShopService shopService;

    @Inject
    ShopPageService pageService;

    @Inject
    ShopResolver resolver;

    @Inject
    ShopReviewService reviewService;

    @Inject
    ObjectMapper json;

    @AfterEach
    void resetSettings() {
        TestPermissionPolicy.matrix = false;
        QuarkusTransaction.requiringNew().run(() -> {
            ShopSettings settings = ShopSettings.forCompany(TestCompanies.one());
            if (settings.isPersistent()) {
                settings.permissions = null;
            }
        });
    }

    private long createPartner(CompanyProfile company) {
        return QuarkusTransaction.requiringNew().call(() -> {
            Partner partner = new Partner();
            partner.company = CompanyProfile.findById(company.id);
            partner.partnerNumber = "RECHT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            partner.companyName = "Huemer Elektro " + partner.partnerNumber;
            partner.email = "office@huemer.example";
            partner.phone = "+43 732 1111";
            partner.commissionPercent = new BigDecimal("10.00");
            partner.address = new Address("Teststraße 1", "4020", "Linz", "Österreich");
            partner.taxIdentifier = new BusinessTaxIdentifier("AT", BusinessTaxIdentifierType.VAT_ID, "ATU12345675");
            partner.persist();
            shopService.enableInTransaction(partner.id, null, "test");
            return partner.id;
        });
    }

    private long createPartner() {
        return createPartner(QuarkusTransaction.requiringNew().call(TestCompanies::one));
    }

    private static <T> T tx(Callable<T> action) {
        return QuarkusTransaction.requiringNew().call(action);
    }

    private static ApiException rejection(Callable<?> action) {
        RuntimeException thrown = assertThrows(RuntimeException.class, () -> tx(action));
        for (Throwable cause = thrown; cause != null; cause = cause.getCause()) {
            if (cause instanceof ApiException api) {
                return api;
            }
        }
        throw new AssertionError("Expected ApiException", thrown);
    }

    private static Partner partner(long id) {
        return Partner.findById(id);
    }

    // Saves the company's matrix through the settings service, as the settings page does.
    private ShopSettingsDto saveMatrix(Consumer<ShopPermissions> change) {
        return tx(() -> {
            CompanyProfile company = TestCompanies.one();
            ShopSettingsDto current = settingsService.get(company);
            ShopPermissions permissions = resolver.permissions(company);
            change.accept(permissions);
            return settingsService.save(company, new ShopSettingsDto.Update(current.reminderEnabled(),
                    current.reminderAfterDays(), current.reminderRepeatDays(), current.recipients(),
                    permissions.toJson(), current.revision()), "test-company");
        });
    }

    private ShopPageDto page(long partnerId, String segment) {
        return tx(() -> editorService.pages(partner(partnerId)).pages().stream()
                .filter(page -> page.segment().equals(segment)).findFirst().orElseThrow());
    }

    private ShopPageDetailDto detail(long partnerId, String segment) {
        ShopPageDto page = page(partnerId, segment);
        return tx(() -> editorService.page(partner(partnerId), page.id()));
    }

    private ShopPageDto save(long partnerId, ShopPageDetailDto detail, JsonNode blocks) {
        ObjectNode content = json.createObjectNode();
        content.set("blocks", blocks);
        return tx(() -> editorService.saveDraft(partner(partnerId), detail.page().id(),
                new ShopEditorRequests.Draft(content, detail.page().version())));
    }

    private ShopState visitors(long partnerId) {
        return tx(() -> {
            PartnerShop shop = shopService.requireEnabled(partner(partnerId));
            return resolver.visitorState(shop, pageService.draftState(shop));
        });
    }

    @Test
    void presetIsDerivedFromTheModesAndNamesTheAffectedShops() {
        createPartner();
        ShopSettingsDto basic = saveMatrix(permissions -> permissions.withPreset(ShopPermissions.Preset.BASIC));
        assertEquals("BASIC", basic.preset());
        assertTrue(basic.affectedShops() >= 1);
        ShopSettingsDto custom = saveMatrix(permissions -> permissions.setMode(ShopPermissionPoint.ARTICLES, Mode.FREE));
        assertEquals("CUSTOM", custom.preset());
        assertEquals("REVIEW", custom.permissions().at("/TEXTS/mode").asText());
        assertEquals("ADVANCED", saveMatrix(permissions -> permissions.withPreset(ShopPermissions.Preset.ADVANCED)).preset());
    }

    @Test
    void unreadableDefaultColoursAreRefused() {
        ApiException refused = rejection(() -> {
            CompanyProfile company = TestCompanies.one();
            ShopSettingsDto current = settingsService.get(company);
            ShopPermissions permissions = resolver.permissions(company);
            permissions.colors.put("text", "#F4F5F7");
            return settingsService.save(company, new ShopSettingsDto.Update(current.reminderEnabled(),
                    current.reminderAfterDays(), current.reminderRepeatDays(), current.recipients(),
                    permissions.toJson(), current.revision()), "test-company");
        });
        assertEquals(400, refused.getStatus());
        assertTrue(refused.getMessage().contains("kaum lesbar"), refused.getMessage());
    }

    @Test
    void manipulatedSavesOfLockedPointsAreRefusedAsAWhole() throws Exception {
        long partnerId = createPartner();
        saveMatrix(permissions -> permissions.withPreset(ShopPermissions.Preset.BASIC));

        ShopThemeDto theme = tx(() -> editorService.theme(partner(partnerId)));
        ObjectNode changed = theme.draft().deepCopy();
        ((ObjectNode) changed.get("colors")).put("primary", "#AA0000");
        ApiException refused = rejection(() -> editorService.saveThemeDraft(partner(partnerId),
                new ShopEditorRequests.ThemeDraft(changed, theme.version())));
        assertEquals(403, refused.getStatus());
        assertEquals("Diese Einstellung legt Ihr Unternehmen fest.", refused.getMessage());

        ShopPageDetailDto home = detail(partnerId, "startseite");
        ArrayNode blocks = home.draft().get("blocks").deepCopy();
        ((ObjectNode) blocks.get(0).get("config")).put("title", "Neuer Titel");
        ((ObjectNode) blocks.get(0).get("config")).put("align", "center");
        assertEquals(403, rejection(() -> save(partnerId, home, blocks)).getStatus());
        // Nothing of the save was stored, not even the allowed title.
        assertFalse(detail(partnerId, "startseite").draft().toString().contains("Neuer Titel"));

        ArrayNode removed = home.draft().get("blocks").deepCopy();
        removed.remove(1);
        assertEquals(403, rejection(() -> save(partnerId, home, removed)).getStatus());
        assertEquals(403, rejection(() -> editorService.createPage(partner(partnerId),
                new ShopEditorRequests.CreatePage("Über uns", "ueber-uns", null))).getStatus());
        assertEquals(403, rejection(() -> editorService.templateContent(partner(partnerId), "startseite-klar"))
                .getStatus());
    }

    @Test
    void basicPartnerEditsTextsOfTheCompanyStructure() {
        long partnerId = createPartner();
        saveMatrix(permissions -> {
            permissions.withPreset(ShopPermissions.Preset.BASIC);
            permissions.templates.put(ShopPageSlot.HOME, "startseite-handwerk");
        });
        ShopPageDetailDto home = detail(partnerId, "startseite");
        JsonNode blocks = home.draft().get("blocks");
        assertEquals(List.of("einstieg", "sortiment", "beratung", "ansprechpartner"),
                blocks.findValuesAsText("key"));
        // Texts are editable: the partner's own text of the same section stays; the image is locked
        // and comes from the company's template.
        assertEquals("Werkzeug und Material für Ihre Projekte", blocks.at("/0/config/title").asText());
        assertEquals("vorlage:holz-bearbeiten", blocks.at("/0/config/imageId").asText());

        ArrayNode edited = blocks.deepCopy();
        ((ObjectNode) edited.get(0).get("config")).put("title", "Willkommen bei {Partnername}");
        save(partnerId, home, edited);

        ShopPageDetailDto after = detail(partnerId, "startseite");
        assertEquals("Willkommen bei {Partnername}", after.draft().at("/blocks/0/config/title").asText());
        // Layout and image stay those of the company's template.
        assertEquals("left", after.draft().at("/blocks/0/config/align").asText());
        String name = tx(() -> partner(partnerId).displayName());
        JsonNode start = visitors(partnerId).onlinePage("startseite").orElseThrow();
        assertEquals("Willkommen bei " + name, start.at("/blocks/0/config/title").asText());
        // Contact data comes from the master data and follows changes without republication.
        assertEquals(name, start.at("/blocks/3/config/name").asText());
        tx(() -> {
            partner(partnerId).phone = "+43 732 2222";
            return null;
        });
        assertEquals("+43 732 2222", visitors(partnerId).onlinePage("startseite").orElseThrow()
                .at("/blocks/3/config/phone").asText());
    }

    @Test
    void unknownPlaceholdersAreRefusedWithTheirName() {
        long partnerId = createPartner();
        ShopPageDetailDto home = detail(partnerId, "startseite");
        ArrayNode edited = home.draft().get("blocks").deepCopy();
        ((ObjectNode) edited.get(0).get("config")).put("title", "Hallo {Vorname}");
        ApiException refused = rejection(() -> save(partnerId, home, edited));
        assertEquals(400, refused.getStatus());
        assertTrue(refused.getMessage().contains("{Vorname}"), refused.getMessage());
    }

    @Test
    void lockingAndUnlockingKeepsThePartnersValues() {
        long partnerId = createPartner();
        ShopThemeDto theme = tx(() -> editorService.theme(partner(partnerId)));
        ObjectNode own = theme.draft().deepCopy();
        ((ObjectNode) own.get("colors")).put("primary", "#112233");
        tx(() -> editorService.saveThemeDraft(partner(partnerId), new ShopEditorRequests.ThemeDraft(own, theme.version())));

        saveMatrix(permissions -> permissions.setMode(ShopPermissionPoint.COLORS, Mode.COMPANY));
        assertEquals("#1B3A57", tx(() -> editorService.theme(partner(partnerId))).draft().at("/colors/primary").asText());
        assertEquals("#1B3A57", visitors(partnerId).theme().at("/colors/primary").asText());
        // A save of the other points keeps the stored own colour.
        ShopThemeDto locked = tx(() -> editorService.theme(partner(partnerId)));
        ObjectNode font = locked.draft().deepCopy();
        font.put("headingFont", "inter");
        tx(() -> editorService.saveThemeDraft(partner(partnerId), new ShopEditorRequests.ThemeDraft(font, locked.version())));

        saveMatrix(permissions -> permissions.setMode(ShopPermissionPoint.COLORS, Mode.FREE));
        ShopThemeDto unlocked = tx(() -> editorService.theme(partner(partnerId)));
        assertEquals("#112233", unlocked.draft().at("/colors/primary").asText());
        assertEquals("inter", unlocked.draft().at("/headingFont").asText());
    }

    @Test
    void lockedStructureKeepsTheOwnSectionsForUnlocking() {
        long partnerId = createPartner();
        ShopPageDetailDto home = detail(partnerId, "startseite");
        ArrayNode own = home.draft().get("blocks").deepCopy();
        ObjectNode extra = own.addObject();
        extra.put("id", UUID.randomUUID().toString());
        extra.put("type", "heading-text");
        extra.putObject("config").put("heading", "Eigener Abschnitt");
        save(partnerId, home, own);

        saveMatrix(permissions -> permissions.withPreset(ShopPermissions.Preset.BASIC));
        assertFalse(detail(partnerId, "startseite").draft().toString().contains("Eigener Abschnitt"));
        ShopPageDetailDto locked = detail(partnerId, "startseite");
        ArrayNode edited = locked.draft().get("blocks").deepCopy();
        ((ObjectNode) edited.get(1).get("config")).put("heading", "Unsere Auswahl");
        save(partnerId, locked, edited);

        saveMatrix(permissions -> permissions.withPreset(ShopPermissions.Preset.ADVANCED));
        JsonNode back = detail(partnerId, "startseite").draft();
        assertTrue(back.toString().contains("Eigener Abschnitt"));
        assertTrue(back.toString().contains("Unsere Auswahl"));
    }

    @Test
    void freePagesOverTheMaximumGoOfflineAndStayInTheDraft() {
        long partnerId = createPartner();
        for (String name : List.of("Über uns", "Kontakt")) {
            ShopPageDetailDto created = tx(() -> editorService.createPage(partner(partnerId),
                    new ShopEditorRequests.CreatePage(name, name.equals("Kontakt") ? "kontakt" : "ueber-uns", "seite-kontakt")));
            tx(() -> editorService.setOnline(partner(partnerId), created.page().id(),
                    new ShopEditorRequests.Online(true, created.page().version())));
        }
        assertTrue(visitors(partnerId).onlinePage("kontakt").isPresent());

        saveMatrix(permissions -> permissions.freePagesMax = 1);
        assertTrue(visitors(partnerId).onlinePage("ueber-uns").isPresent());
        assertTrue(visitors(partnerId).onlinePage("kontakt").isEmpty());
        assertFalse(page(partnerId, "kontakt").online());
        assertTrue(tx(() -> ShopPage.<ShopPage>find("shop.partner.id = ?1 and segment = ?2", partnerId, "kontakt")
                .firstResult().online));
        ShopPageDto kontakt = page(partnerId, "kontakt");
        assertEquals(409, rejection(() -> editorService.setOnline(partner(partnerId), kontakt.id(),
                new ShopEditorRequests.Online(true, kontakt.version()))).getStatus());
    }

    @Test
    void reviewRequirementFollowsTheMatrix() {
        long partnerId = createPartner();
        TestShops.release(partnerId);
        TestPermissionPolicy.matrix = true;
        saveMatrix(permissions -> {
            permissions.withPreset(ShopPermissions.Preset.ADVANCED);
            permissions.setMode(ShopPermissionPoint.TEXTS, Mode.REVIEW);
        });
        ShopPageDetailDto home = detail(partnerId, "startseite");
        ArrayNode layout = home.draft().get("blocks").deepCopy();
        ((ObjectNode) layout.get(0).get("config")).put("align", "center");
        save(partnerId, home, layout);
        assertEquals("publish", tx(() -> reviewService.preview(partner(partnerId))).result());

        ShopPageDetailDto again = detail(partnerId, "startseite");
        ArrayNode text = again.draft().get("blocks").deepCopy();
        ((ObjectNode) text.get(0).get("config")).put("title", "Neu");
        save(partnerId, again, text);
        assertEquals("submit", tx(() -> reviewService.preview(partner(partnerId))).result());
    }

    @Test
    void settingsOfOneCompanyNeverReachAnotherCompanysShops() {
        long other = createPartner(QuarkusTransaction.requiringNew().call(TestCompanies::two));
        saveMatrix(permissions -> permissions.withPreset(ShopPermissions.Preset.BASIC));
        ShopEditableDto editable = tx(() -> editorService.editable(partner(other)));
        assertTrue(editable.structure());
        assertFalse(editable.hasHidden());
        long own = createPartner();
        ShopEditableDto basic = tx(() -> editorService.editable(partner(own)));
        assertFalse(basic.structure());
        assertTrue(basic.hasHidden());
        assertEquals(List.of("buttonLabel", "text", "title"), basic.fields().get("hero"));
    }
}
