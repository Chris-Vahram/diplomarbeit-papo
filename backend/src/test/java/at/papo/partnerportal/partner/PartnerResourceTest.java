package at.papo.partnerportal.partner;

import at.papo.partnerportal.support.KeycloakTestTokens;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import jakarta.inject.Inject;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;

@QuarkusTest
class PartnerResourceTest {

    private static final String SAMPLE_ADDRESS_JSON = "{\"street\":\"Teststraße\","
            + "\"postalCode\":\"4020\",\"city\":\"Linz\",\"country\":\"Österreich\"}";
    private static final String SAMPLE_TAX_JSON = "{\"country\":\"AT\",\"type\":\"VAT_ID\",\"value\":\"ATU12345678\"}";

    @Inject
    KeycloakTestTokens tokens;

    @Test
    void companyListsSeededPartners() {
        String token = tokens.tokenFor("company-demo", "company-demo");

        given().auth().oauth2(token)
                .when().get("/api/company/partners")
                .then().statusCode(200)
                .body("size()", greaterThanOrEqualTo(3));
    }

    @Test
    void companyCreateRejectsDuplicatePartnerNumber() {
        String token = tokens.tokenFor("company-demo", "company-demo");

        given().auth().oauth2(token).contentType("application/json")
                .body("{\"partnerNumber\":\"PARTNER-DEMO\",\"firstName\":\"Test\",\"lastName\":\"Duplikat\",\"address\":" + SAMPLE_ADDRESS_JSON
                        + ",\"commissionPercent\":5,\"taxIdentifier\":" + SAMPLE_TAX_JSON + "}")
                .when().post("/api/company/partners")
                .then().statusCode(409);
    }

    @Test
    void companyCreateRejectsDuplicatePartnerNumberDifferingOnlyByCase() {
        String token = tokens.tokenFor("company-demo", "company-demo");

        given().auth().oauth2(token).contentType("application/json")
                .body("{\"partnerNumber\":\"partner-demo\",\"firstName\":\"Test\",\"lastName\":\"Duplikat Kleinschreibung\",\"address\":"
                        + SAMPLE_ADDRESS_JSON + ",\"commissionPercent\":5,\"taxIdentifier\":" + SAMPLE_TAX_JSON + "}")
                .when().post("/api/company/partners")
                .then().statusCode(409);
    }

    // Guards the case-variant-duplicate hole (design.md Decision 2): storing the canonical
    // upper-case form means the login match resolves to at most one partner.
    @Test
    void companyCreatedPartnerNumberIsCanonicalizedToUpperCase() {
        String token = tokens.tokenFor("company-demo", "company-demo");

        given().auth().oauth2(token).contentType("application/json")
                .body("{\"partnerNumber\":\"p-9104\",\"firstName\":\"Test\",\"lastName\":\"Kleinschreibung\",\"address\":" + SAMPLE_ADDRESS_JSON
                        + ",\"commissionPercent\":5,\"taxIdentifier\":" + SAMPLE_TAX_JSON + ",\"internalNote\":\"Erstnotiz\"}")
                .when().post("/api/company/partners")
                .then().statusCode(200)
                .body("partnerNumber", is("P-9104"))
                .body("internalNote", is("Erstnotiz"));

        given().auth().oauth2(token).contentType("application/json")
                .body("{\"partnerNumber\":\"P-9104\",\"firstName\":\"Test\",\"lastName\":\"Zweiter Versuch\",\"address\":" + SAMPLE_ADDRESS_JSON
                        + ",\"commissionPercent\":5,\"taxIdentifier\":" + SAMPLE_TAX_JSON + "}")
                .when().post("/api/company/partners")
                .then().statusCode(409);
    }

    // The duplicate pre-check must compare canonical (trimmed+upper-cased) values, not the raw
    // request body - otherwise a whitespace-padded duplicate slips past the friendly 409 and
    // hits the DB unique constraint directly as an unhandled 500.
    @Test
    void companyCreateRejectsDuplicatePartnerNumberWithPaddedWhitespace() {
        String token = tokens.tokenFor("company-demo", "company-demo");

        given().auth().oauth2(token).contentType("application/json")
                .body("{\"partnerNumber\":\"P-9105\",\"firstName\":\"Test\",\"lastName\":\"Original\",\"address\":" + SAMPLE_ADDRESS_JSON
                        + ",\"commissionPercent\":5,\"taxIdentifier\":" + SAMPLE_TAX_JSON + "}")
                .when().post("/api/company/partners")
                .then().statusCode(200);

        given().auth().oauth2(token).contentType("application/json")
                .body("{\"partnerNumber\":\"  P-9105  \",\"firstName\":\"Test\",\"lastName\":\"Duplikat mit Leerzeichen\",\"address\":"
                        + SAMPLE_ADDRESS_JSON + ",\"commissionPercent\":5,\"taxIdentifier\":" + SAMPLE_TAX_JSON + "}")
                .when().post("/api/company/partners")
                .then().statusCode(409)
                .body("message", is("Partnernummer bereits vergeben."));
    }

    @Test
    void companyCreateRejectsCommissionAboveOneHundred() {
        String token = tokens.tokenFor("company-demo", "company-demo");

        given().auth().oauth2(token).contentType("application/json")
                .body("{\"partnerNumber\":\"P-9101\",\"firstName\":\"Test\",\"lastName\":\"Zu hohe Provision\",\"address\":"
                        + SAMPLE_ADDRESS_JSON + ",\"commissionPercent\":150}")
                .when().post("/api/company/partners")
                .then().statusCode(400);
    }

    @Test
    void companyCreateRejectsMissingRequiredFields() {
        String token = tokens.tokenFor("company-demo", "company-demo");

        given().auth().oauth2(token).contentType("application/json")
                .body("{\"firstName\":\"Test\",\"lastName\":\"Ohne Nummer\",\"commissionPercent\":5}")
                .when().post("/api/company/partners")
                .then().statusCode(400);

        given().auth().oauth2(token).contentType("application/json")
                .body("{\"partnerNumber\":\"P-9999\",\"firstName\":\"Test\",\"lastName\":\"Ohne Provision\"}")
                .when().post("/api/company/partners")
                .then().statusCode(400);
    }

    @Test
    void companyInternalNoteIsBoundedAndPrivateFromPartner() {
        String companyToken = tokens.tokenFor("company-demo", "company-demo");
        long partnerId = partner1001Id();
        String originalState = given().auth().oauth2(companyToken)
                .when().get("/api/company/partners/" + partnerId)
                .then().statusCode(200)
                .extract().asString();
        String note = ("ÄÖÜß\n").repeat(800);

        try {
            updatePartner(companyToken, partnerId, originalState, note)
                    .body("internalNote", is(note));

            updatePartner(companyToken, partnerId, originalState, note + "x")
                    .statusCode(400);

            given().auth().oauth2(companyToken)
                    .when().get("/api/company/partners/" + partnerId)
                    .then().statusCode(200)
                    .body("internalNote", is(note));

            given().auth().oauth2(companyToken).contentType("application/json")
                    .body(legacyPartnerUpdateBody(originalState))
                    .when().put("/api/company/partners/" + partnerId)
                    .then().statusCode(200)
                    .body("internalNote", is(note));

            updatePartner(companyToken, partnerId, originalState, null)
                    .body("internalNote", is((Object) null));
            updatePartner(companyToken, partnerId, originalState, note)
                    .body("internalNote", is(note));

            String partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
            given().auth().oauth2(partnerToken)
                    .when().get("/api/partner/profile")
                    .then().statusCode(200)
                    .body("$", not(hasKey("internalNote")));

            given().auth().oauth2(partnerToken).contentType("application/json")
                    .body(partnerContactBody(originalState, "Manipuliert"))
                    .when().put("/api/partner/profile")
                    .then().statusCode(200)
                    .body("$", not(hasKey("internalNote")));

            given().auth().oauth2(companyToken)
                    .when().get("/api/company/partners/" + partnerId)
                    .then().statusCode(200)
                    .body("internalNote", is(note))
                    .body("taxIdentifier.value", is("ATU12345678"));

            assertResponseDoesNotExposeInternalNote(companyToken, "/api/company/orders");
            assertResponseDoesNotExposeInternalNote(companyToken, "/api/company/orders/export");
            assertResponseDoesNotExposeInternalNote(companyToken, "/api/company/commissions/export");
            assertResponseDoesNotExposeInternalNote(companyToken, "/api/company/dashboard");
            assertResponseDoesNotExposeInternalNote(companyToken, "/api/company/products");
            assertResponseDoesNotExposeInternalNote(partnerToken, "/api/partner/profile");
            assertResponseDoesNotExposeInternalNote(partnerToken, "/api/partner/products");
            assertResponseDoesNotExposeInternalNote(partnerToken, "/api/partner/orders");
            assertResponseDoesNotExposeInternalNote(partnerToken, "/api/partner/dashboard");

            updatePartner(companyToken, partnerId, originalState, "")
                    .body("internalNote", is((Object) null));
        } finally {
            String originalNote = io.restassured.path.json.JsonPath.from(originalState).getString("internalNote");
            updatePartner(companyToken, partnerId, originalState, originalNote == null ? "" : originalNote);
        }
    }

    // Access-control edge case (auth-access-control spec, "Inactive partner
    // blocking"): deactivating via the same PUT the company UI uses must lock
    // the partner out of its own endpoints immediately - CurrentPartner.resolve()
    // is the single enforcement point for this, shared by every partner-scoped
    // resource.
    @Test
    void inactivePartnerIsBlockedFromPartnerEndpoints() {
        String companyToken = tokens.tokenFor("company-demo", "company-demo");
        long partnerId = partner1001Id();
        String originalState = given().auth().oauth2(companyToken)
                .when().get("/api/company/partners/" + partnerId)
                .then().statusCode(200)
                .extract().asString();

        setActive(companyToken, partnerId, originalState, false);

        String partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
        given().auth().oauth2(partnerToken)
                .when().get("/api/partner/profile")
                .then().statusCode(403);

        // Restore so later tests relying on partner-demo being active keep working.
        setActive(companyToken, partnerId, originalState, true);

        given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo"))
                .when().get("/api/partner/profile")
                .then().statusCode(200);
    }

    private long partner1001Id() {
        return Partner.<Partner>find("partnerNumber", "PARTNER-DEMO").firstResult().id;
    }

    private void setActive(String companyToken, long partnerId, String currentStateJson, boolean active) {
        io.restassured.path.json.JsonPath current = io.restassured.path.json.JsonPath.from(currentStateJson);
        String addressJson = String.format(
                "{\"street\":\"%s\",\"postalCode\":\"%s\",\"city\":\"%s\",\"country\":\"%s\"}",
                current.getString("address.street"),
                current.getString("address.postalCode"), current.getString("address.city"),
                current.getString("address.country"));
        // PUT is a full replace - every field the DTO carries must be round-tripped here,
        // or this restore-after-toggle helper silently wipes it.
        String body = String.format(
                "{\"partnerNumber\":\"%s\",\"companyName\":%s,\"firstName\":%s,\"lastName\":%s,\"address\":%s,\"email\":%s,\"phone\":%s,"
                        + "\"commissionPercent\":%s,\"taxIdentifier\":" + SAMPLE_TAX_JSON + ",\"internalNote\":%s,\"active\":%s}",
                current.getString("partnerNumber"), quoteOrNull(current.getString("companyName")),
                quoteOrNull(current.getString("firstName")), quoteOrNull(current.getString("lastName")),
                addressJson, quoteOrNull(current.getString("email")),
                quoteOrNull(current.getString("phone")), current.getString("commissionPercent"),
                quoteOrNull(current.getString("internalNote")), active);

        given().auth().oauth2(companyToken).contentType("application/json")
                .body(body)
                .when().put("/api/company/partners/" + partnerId)
                .then().statusCode(200)
                .body("active", is(active));
    }

    private String quoteOrNull(String value) {
        return value == null ? "null" : "\"" + value.replace("\\", "\\\\")
                .replace("\"", "\\\"").replace("\r", "\\r").replace("\n", "\\n") + "\"";
    }

    private io.restassured.response.ValidatableResponse updatePartner(String companyToken, long partnerId,
            String currentStateJson, String internalNote) {
        io.restassured.path.json.JsonPath current = io.restassured.path.json.JsonPath.from(currentStateJson);
        String addressJson = String.format(
                "{\"street\":\"%s\",\"postalCode\":\"%s\",\"city\":\"%s\",\"country\":\"%s\"}",
                current.getString("address.street"),
                current.getString("address.postalCode"), current.getString("address.city"),
                current.getString("address.country"));
        String body = String.format(
                "{\"partnerNumber\":\"%s\",\"companyName\":%s,\"firstName\":%s,\"lastName\":%s,\"address\":%s,\"email\":%s,\"phone\":%s,"
                        + "\"commissionPercent\":%s,\"taxIdentifier\":" + SAMPLE_TAX_JSON + ",\"internalNote\":%s,\"active\":%s}",
                current.getString("partnerNumber"), quoteOrNull(current.getString("companyName")),
                quoteOrNull(current.getString("firstName")), quoteOrNull(current.getString("lastName")), addressJson,
                quoteOrNull(current.getString("email")), quoteOrNull(current.getString("phone")),
                current.getString("commissionPercent"), quoteOrNull(internalNote), current.getBoolean("active"));

        return given().auth().oauth2(companyToken).contentType("application/json")
                .body(body)
                .when().put("/api/company/partners/" + partnerId)
                .then();
    }

    private String legacyPartnerUpdateBody(String currentStateJson) {
        io.restassured.path.json.JsonPath current = io.restassured.path.json.JsonPath.from(currentStateJson);
        String addressJson = String.format(
                "{\"street\":\"%s\",\"postalCode\":\"%s\",\"city\":\"%s\",\"country\":\"%s\"}",
                current.getString("address.street"),
                current.getString("address.postalCode"), current.getString("address.city"),
                current.getString("address.country"));
        return String.format(
                "{\"partnerNumber\":\"%s\",\"companyName\":%s,\"firstName\":%s,\"lastName\":%s,\"address\":%s,\"email\":%s,\"phone\":%s,"
                        + "\"commissionPercent\":%s,\"taxIdentifier\":" + SAMPLE_TAX_JSON + ",\"active\":%s}",
                current.getString("partnerNumber"), quoteOrNull(current.getString("companyName")),
                quoteOrNull(current.getString("firstName")), quoteOrNull(current.getString("lastName")), addressJson,
                quoteOrNull(current.getString("email")), quoteOrNull(current.getString("phone")),
                current.getString("commissionPercent"), current.getBoolean("active"));
    }

    private void assertResponseDoesNotExposeInternalNote(String token, String path) {
        String response = given().auth().oauth2(token)
                .when().get(path)
                .then().statusCode(200)
                .extract().asString();
        assertFalse(response.contains("internalNote"), path + " darf internalNote nicht enthalten");
    }

    private String partnerContactBody(String currentStateJson, String internalNote) {
        io.restassured.path.json.JsonPath current = io.restassured.path.json.JsonPath.from(currentStateJson);
        return String.format(
                "{\"address\":{\"street\":\"%s\","
                        + "\"postalCode\":\"%s\",\"city\":\"%s\",\"country\":\"%s\"},"
                        + "\"email\":%s,\"phone\":%s,\"internalNote\":%s,"
                        + "\"taxIdentifier\":{\"country\":\"AT\",\"type\":\"VAT_ID\",\"value\":\"ATU00000000\"}}",
                current.getString("address.street"), current.getString("address.postalCode"),
                current.getString("address.city"), current.getString("address.country"),
                quoteOrNull(current.getString("email")), quoteOrNull(current.getString("phone")),
                quoteOrNull(internalNote));
    }

    // Keycloak's username claim comes back lowercase ("partner-demo"); the seeded partner's
    // canonical partnerNumber is upper-case ("PARTNER-DEMO") - proves resolve() folds case
    // via toUpperCase, not just an exact-case match (partner-management spec scenario
    // "Lowercased Keycloak username still resolves").
    @Test
    void partnerLoginResolvesViaCaseFoldedPartnerNumber() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");

        given().auth().oauth2(token)
                .when().get("/api/partner/profile")
                .then().statusCode(200)
                .body("partnerNumber", is("PARTNER-DEMO"));
    }

    // Renaming the partner number no longer unlinks the login (bind-partner-login-to-oidc-subject);
    // unlinked/fallback cases are covered in PartnerLoginTest.

    @Test
    void partnerCannotAccessCompanyPartnerManagement() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");

        given().auth().oauth2(token)
                .when().get("/api/company/partners")
                .then().statusCode(403);
    }

    @Test
    void partnerSeesAndEditsOwnContactDataOnly() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");

        given().auth().oauth2(token)
                .when().get("/api/partner/profile")
                .then().statusCode(200)
                .body("partnerNumber", is("PARTNER-DEMO"))
                .body("commissionPercent", is(10.0f));

        given().auth().oauth2(token).contentType("application/json")
                .body("{\"address\":{\"street\":\"Neue Adresse\","
                        + "\"postalCode\":\"4020\",\"city\":\"Linz\",\"country\":\"Österreich\"},"
                        + "\"email\":\"partner-demo@example.at\",\"phone\":\"+43 660 1234567\"}")
                .when().put("/api/partner/profile")
                .then().statusCode(200)
                .body("address.street", is("Neue Adresse"))
                .body("commissionPercent", is(10.0f));
    }

    // extend-partner-master-data: person fields and display name.
    @Test
    void companyCreatesPartnerAsPersonWithDisplayName() {
        String token = tokens.tokenFor("company-demo", "company-demo");
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"partnerNumber\":\"P-9201\",\"salutation\":\"FRAU\",\"titlePrefix\":\"Dr.\",\"firstName\":\"Eva\","
                        + "\"lastName\":\"Moser\",\"titleSuffix\":\"MSc\",\"address\":" + SAMPLE_ADDRESS_JSON
                        + ",\"commissionPercent\":5,\"taxIdentifier\":" + SAMPLE_TAX_JSON + "}")
                .when().post("/api/company/partners")
                .then().statusCode(200)
                .body("name", is("Dr. Eva Moser, MSc"))
                .body("salutation", is("FRAU"))
                .body("companyName", is((Object) null));
    }

    @Test
    void missingNamesAndInvalidSalutationAreRejected() {
        String token = tokens.tokenFor("company-demo", "company-demo");
        String rest = "\"address\":" + SAMPLE_ADDRESS_JSON + ",\"commissionPercent\":5,\"taxIdentifier\":" + SAMPLE_TAX_JSON + "}";
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"partnerNumber\":\"P-9202\",\"lastName\":\"Ohne Vorname\"," + rest)
                .when().post("/api/company/partners").then().statusCode(400);
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"partnerNumber\":\"P-9203\",\"firstName\":\"Ohne\"," + rest)
                .when().post("/api/company/partners").then().statusCode(400);
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"partnerNumber\":\"P-9204\",\"salutation\":\"Dr.\",\"firstName\":\"A\",\"lastName\":\"B\"," + rest)
                .when().post("/api/company/partners").then().statusCode(400)
                .body("message", is("Bitte eine gültige Anrede wählen."));
    }

    @Test
    void addressWithoutStreetIsRejected() {
        String token = tokens.tokenFor("company-demo", "company-demo");
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"partnerNumber\":\"P-9205\",\"firstName\":\"A\",\"lastName\":\"B\",\"address\":{\"street\":\" \","
                        + "\"postalCode\":\"4020\",\"city\":\"Linz\",\"country\":\"Österreich\"},\"commissionPercent\":5,"
                        + "\"taxIdentifier\":" + SAMPLE_TAX_JSON + "}")
                .when().post("/api/company/partners").then().statusCode(400);
    }
}
