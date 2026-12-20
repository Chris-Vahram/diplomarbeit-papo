package at.papo.partnerportal.shop;

import at.papo.partnerportal.common.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;

import static at.papo.partnerportal.shop.ShopPermissionPolicy.Mode;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// shop-permissions "Presets" and "Company defaults": review as fallback, derived preset,
// validation of a company's save.
class ShopPermissionsTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    static JsonNode baseTheme() {
        try {
            return MAPPER.readTree(ShopPermissionsTest.class.getClassLoader()
                    .getResourceAsStream(ShopTemplateCatalog.DIR + "theme.json"));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static ShopPermissions stored(String json) {
        return ShopPermissions.stored(json, baseTheme(), text -> {
            try {
                return MAPPER.readTree(text);
            } catch (IOException exception) {
                throw new IllegalArgumentException(exception);
            }
        });
    }

    private static ShopPermissions parse(JsonNode json) {
        return ShopPermissions.parse(json, baseTheme(), (slot, id) -> id.startsWith(slot == ShopPageSlot.HOME
                ? "startseite-" : slot == ShopPageSlot.ARTICLES ? "artikel-" : "artikeldetail-"));
    }

    @Test
    void withoutSettingsEverythingNeedsReview() {
        ShopPermissions permissions = stored(null);
        // Every change is reviewed, as before the matrix; no preset matches.
        for (ShopPermissionPoint point : ShopPermissionPoint.values()) {
            assertEquals(Mode.REVIEW, permissions.mode(point), point.name());
        }
        assertEquals(ShopPermissions.Preset.CUSTOM, permissions.preset());
        assertEquals(3, permissions.freePagesMax);
        assertTrue(permissions.anyEditable());
        assertEquals("startseite-klar", permissions.template(ShopPageSlot.HOME));
        // Broken stored values never fail a read.
        assertEquals(Mode.REVIEW, stored("{\"COLORS\": {\"mode\": \"KAPUTT\"}}").mode(ShopPermissionPoint.COLORS));
        assertEquals(ShopPermissions.Preset.ADVANCED, ShopPermissions.advanced(baseTheme()).preset());
    }

    @Test
    void basicPresetThenIndividualChangeIsCustom() {
        ShopPermissions permissions = stored(null).withPreset(ShopPermissions.Preset.BASIC);
        assertEquals(ShopPermissions.Preset.BASIC, permissions.preset());
        assertEquals(0, permissions.freePagesMax);
        assertEquals(Mode.REVIEW, permissions.mode(ShopPermissionPoint.TEXTS));
        assertEquals(Mode.REVIEW, permissions.mode(ShopPermissionPoint.ARTICLES));
        assertEquals(Mode.REVIEW, permissions.mode(ShopPermissionPoint.CONTACT));
        assertEquals(Mode.COMPANY, permissions.mode(ShopPermissionPoint.COLORS));

        permissions.setMode(ShopPermissionPoint.ARTICLES, Mode.FREE);
        assertEquals(ShopPermissions.Preset.CUSTOM, permissions.preset());
        assertEquals(Mode.COMPANY, permissions.mode(ShopPermissionPoint.STRUCTURE));
    }

    @Test
    void storedFormRoundTripsWithDefaults() {
        ShopPermissions permissions = stored(null).withPreset(ShopPermissions.Preset.BASIC);
        ObjectNode json = permissions.toJson();
        ((ObjectNode) json.get("TEMPLATES").get("default")).put("HOME", "startseite-handwerk");
        json.with("FORM").put("default", "handwerk");
        json.with("INQUIRY_FORM").put("default", true);
        ShopPermissions saved = parse(json);
        ShopPermissions reread = stored(saved.toJson().toString());
        assertEquals(ShopPermissions.Preset.BASIC, reread.preset());
        assertEquals("startseite-handwerk", reread.template(ShopPageSlot.HOME));
        assertEquals("handwerk", reread.defaultTheme().get("form").asText());
        assertTrue(reread.inquiryForm);
    }

    @Test
    void invalidSavesAreRefused() {
        ObjectNode tooMany = stored(null).toJson();
        tooMany.with("FREE_PAGES").put("default", 4);
        assertEquals(400, assertThrows(ApiException.class, () -> parse(tooMany)).getStatus());

        ObjectNode unknownTemplate = stored(null).toJson();
        ((ObjectNode) unknownTemplate.get("TEMPLATES").get("default")).put("HOME", "artikel-klar");
        assertThrows(ApiException.class, () -> parse(unknownTemplate));

        ObjectNode badColour = stored(null).toJson();
        ((ObjectNode) badColour.get("COLORS").get("default")).put("text", "rot");
        assertThrows(ApiException.class, () -> parse(badColour));

        ObjectNode unknownPoint = stored(null).toJson();
        unknownPoint.putObject("WERBUNG").put("mode", "FREE");
        assertThrows(ApiException.class, () -> parse(unknownPoint));

        ObjectNode noMode = stored(null).toJson();
        noMode.with("TEXTS").remove("mode");
        assertThrows(ApiException.class, () -> parse(noMode));
    }
}
