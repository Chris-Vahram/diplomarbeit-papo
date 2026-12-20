package at.papo.partnerportal.customer;

import at.papo.partnerportal.doi.CustomerDoiService;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.support.KeycloakTestTokens;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// partner-own-order "Own customer per partner", customer-management "Own customer pinned and
// protected", company-customer-management "Company sees own customers marked", customer-double-opt-in.
@QuarkusTest
class OwnCustomerTest {

    @Inject
    KeycloakTestTokens tokens;

    @Inject
    OwnCustomerMigrationService migrationService;

    @Inject
    CustomerDoiService doiService;

    private String company() {
        return tokens.tokenFor("company-demo", "company-demo");
    }

    private static Map<String, Object> partnerBody(String number, String companyName, String street) {
        Map<String, Object> body = new HashMap<>(Map.of(
                "partnerNumber", number, "salutation", "FRAU", "firstName", "Anna", "lastName", "Huber",
                "email", "anna.huber@example.at", "phone", "+43 660 1111111",
                "address", Map.of("street", street, "postalCode", "4020", "city", "Linz", "country", "Österreich"),
                "taxIdentifier", Map.of("country", "AT", "type", "VAT_ID", "value", "ATU55555555")));
        if (companyName != null) {
            body.put("companyName", companyName);
        }
        return body;
    }

    private long createPartner(Map<String, Object> body) {
        return given().auth().oauth2(company()).contentType(ContentType.JSON).body(body)
                .when().post("/api/company/partners").then().statusCode(200).extract().jsonPath().getLong("id");
    }

    private static Kunde own(long partnerId) {
        return QuarkusTransaction.requiringNew().call(() -> {
            assertEquals(1, Kunde.count("ownerPartner.id = ?1 and origin = ?2", partnerId, KundeOrigin.SELF));
            Kunde kunde = OwnCustomerService.find(Partner.findById(partnerId));
            Kunde.getEntityManager().detach(kunde);
            return kunde;
        });
    }

    @Test
    void newPrivatePartnerGetsMirroredOwnCustomer() {
        long id = createPartner(partnerBody("P-OWN-1", null, "Hauptstraße 1"));
        Kunde kunde = own(id);
        assertEquals("Anna Huber", kunde.displayName());
        assertEquals(CustomerType.PRIVAT, kunde.customerType);
        assertNull(kunde.companyName);
        assertEquals("AT", kunde.address.country);
        assertEquals(CustomerLanguage.DE, kunde.language);
        assertNull(kunde.doiStatus);
        assertEquals("+43 660 1111111", kunde.phone);
    }

    @Test
    void companyPartnerIsFirmaAndCompanyUpdateIsMirrored() {
        long id = createPartner(partnerBody("P-OWN-2", "Huber Handel OG", "Hauptstraße 1"));
        assertEquals(CustomerType.FIRMA, own(id).customerType);
        assertEquals("Huber Handel OG", own(id).displayName());

        given().auth().oauth2(company()).contentType(ContentType.JSON)
                .body(partnerBody("P-OWN-2", null, "Hauptstraße 5"))
                .when().put("/api/company/partners/" + id).then().statusCode(200);
        Kunde kunde = own(id);
        assertEquals("Hauptstraße 5", kunde.address.street);
        assertEquals(CustomerType.PRIVAT, kunde.customerType);
        assertNull(kunde.companyName);
    }

    @Test
    void partnerSelfEditIsMirrored() {
        String partner = tokens.tokenFor("partner-demo", "partner-demo");
        long partnerId = QuarkusTransaction.requiringNew().call(() ->
                Partner.<Partner>find("partnerNumber", "PARTNER-DEMO").firstResult().id);
        Map<String, Object> before = given().auth().oauth2(partner).when().get("/api/partner/profile")
                .then().statusCode(200).extract().jsonPath().getMap("");
        try {
            given().auth().oauth2(partner).contentType(ContentType.JSON)
                    .body(Map.of("address", Map.of("street", "Selbstweg 9", "postalCode", "4020", "city", "Linz",
                            "country", "AT"), "email", "selbst@example.at", "phone", "+43 660 9999999"))
                    .when().put("/api/partner/profile").then().statusCode(200);
            Kunde kunde = own(partnerId);
            assertEquals("Selbstweg 9", kunde.address.street);
            assertEquals("selbst@example.at", kunde.email);
            assertEquals("+43 660 9999999", kunde.phone);
        } finally {
            given().auth().oauth2(partner).contentType(ContentType.JSON)
                    .body(Map.of("address", before.get("address"), "email", before.get("email"),
                            "phone", before.get("phone")))
                    .when().put("/api/partner/profile").then().statusCode(200);
        }
    }

    @Test
    void importedPartnerGetsOwnCustomer() {
        byte[] csv = ("Nr,Vorname,Nachname,Firma,Strasse,PLZ,Ort,Land,Steuerland,Steuerart,Steuernummer\n"
                + "P-OWN-IMP,Berta,Import,Import KG,Importweg 2,4020,Linz,Österreich,AT,VAT_ID,ATU45678911\n")
                .getBytes(StandardCharsets.UTF_8);
        String mapping = "{\"partnerNumber\":\"Nr\",\"firstName\":\"Vorname\",\"lastName\":\"Nachname\","
                + "\"companyName\":\"Firma\",\"street\":\"Strasse\",\"postalCode\":\"PLZ\",\"city\":\"Ort\","
                + "\"country\":\"Land\",\"taxCountry\":\"Steuerland\",\"taxIdentifierType\":\"Steuerart\","
                + "\"taxIdentifierValue\":\"Steuernummer\"}";
        given().auth().oauth2(company()).multiPart("file", "partner.csv", csv, "text/csv")
                .multiPart("mapping", mapping)
                .when().post("/api/company/import/partners/commit").then().statusCode(200).body("acceptedCount", is(1));
        long id = QuarkusTransaction.requiringNew().call(() ->
                Partner.<Partner>find("partnerNumber", "P-OWN-IMP").firstResult().id);
        Kunde kunde = own(id);
        assertEquals("Import KG", kunde.displayName());
        assertEquals("Importweg 2", kunde.address.street);
    }

    @Test
    void startupMigrationIsIdempotent() {
        migrationService.migrate();
        migrationService.migrate();
        QuarkusTransaction.requiringNew().run(() -> {
            for (Partner partner : Partner.<Partner>listAll()) {
                assertEquals(1, Kunde.count("ownerPartner = ?1 and origin = ?2", partner, KundeOrigin.SELF),
                        partner.partnerNumber);
            }
            assertEquals(0, at.papo.partnerportal.order.Order.count("purpose is null"));
        });
    }

    // Deploy fix: a database from before partner-own-order keeps kunde_origin_check without SELF
    // (schema strategy "update" never widens it); the migration must rebuild it before creating
    // own customers, otherwise the backend does not start.
    @Test
    void migrationWidensOldOriginConstraintBeforeCreatingOwnCustomers() {
        long id = createPartner(partnerBody("P-OWN-MIG", null, "Hauptstraße 9"));
        QuarkusTransaction.requiringNew().run(() -> {
            var em = Kunde.getEntityManager();
            em.createNativeQuery("DELETE FROM kunde WHERE ownerpartner_id = ?1 AND origin = 'SELF'")
                    .setParameter(1, id).executeUpdate();
            em.createNativeQuery("ALTER TABLE kunde DROP CONSTRAINT "
                    + OwnCustomerMigrationService.ORIGIN_CONSTRAINT).executeUpdate();
            // NOT VALID: the other partners' own customers already exist in the test database.
            em.createNativeQuery("ALTER TABLE kunde ADD CONSTRAINT "
                    + OwnCustomerMigrationService.ORIGIN_CONSTRAINT
                    + " CHECK (origin IN ('PORTAL', 'SHOP')) NOT VALID").executeUpdate();
        });

        migrationService.migrate();

        assertEquals("Anna Huber", own(id).displayName());
        String definition = QuarkusTransaction.requiringNew().call(() -> (String) Kunde.getEntityManager()
                .createNativeQuery("select pg_get_constraintdef(oid) from pg_constraint where conname = ?1")
                .setParameter(1, OwnCustomerMigrationService.ORIGIN_CONSTRAINT).getSingleResult());
        assertTrue(definition.contains("SELF"), definition);
    }

    @Test
    void partnerCannotEditOrDeleteOwnCustomerAndListShowsIt() {
        String partner = tokens.tokenFor("partner-demo", "partner-demo");
        long partnerId = QuarkusTransaction.requiringNew().call(() ->
                Partner.<Partner>find("partnerNumber", "PARTNER-DEMO").firstResult().id);
        long ownId = own(partnerId).id;
        String body = "{\"lastName\":\"Anders\",\"email\":\"a@example.at\",\"address\":{\"street\":\"X 1\","
                + "\"postalCode\":\"4020\",\"city\":\"Linz\",\"country\":\"AT\"}," + at.papo.partnerportal.support.CustomerJson.MASTER
                + "\"authorization\":{\"authorization\":true,\"privacy\":true,\"withdrawal\":true,\"terms\":true}}";
        given().auth().oauth2(partner).contentType(ContentType.JSON).body(body)
                .when().put("/api/partner/customers/" + ownId).then().statusCode(409)
                .body("message", is(OwnCustomerService.PARTNER_EDIT_REJECTED));
        given().auth().oauth2(partner).when().delete("/api/partner/customers/" + ownId).then().statusCode(409);
        given().auth().oauth2(company()).contentType(ContentType.JSON).body(body)
                .when().put("/api/company/customers/" + ownId).then().statusCode(409)
                .body("message", is(OwnCustomerService.COMPANY_EDIT_REJECTED));
        assertFalse("Anders".equals(own(partnerId).lastName));
        given().auth().oauth2(partner).when().get("/api/partner/customers").then().statusCode(200)
                .body("find { it.id == " + ownId + " }.origin", is("SELF"));
        given().auth().oauth2(company()).when().get("/api/company/customers").then().statusCode(200)
                .body("find { it.customer.id == " + ownId + " }.customer.origin", is("SELF"));
    }

    @Test
    void doiJobsSkipOwnCustomer() {
        long partnerId = QuarkusTransaction.requiringNew().call(() ->
                Partner.<Partner>find("partnerNumber", "PARTNER-DEMO").firstResult().id);
        long ownId = own(partnerId).id;
        // Forced into overdue DOI states: the jobs must still never pick the own customer.
        try {
            QuarkusTransaction.requiringNew().run(() -> {
                Kunde kunde = Kunde.findById(ownId);
                kunde.doiStatus = DoiStatus.OFFEN;
                kunde.doiDeadline = Instant.now().minusSeconds(3600);
            });
            assertFalse(doiService.dueForExpiry().contains(ownId));
            QuarkusTransaction.requiringNew().run(() -> {
                Kunde kunde = Kunde.findById(ownId);
                kunde.doiStatus = DoiStatus.ABGELAUFEN;
                kunde.doiExpiredAt = Instant.now().minusSeconds(40L * 24 * 3600);
            });
            assertFalse(doiService.dueForDeletion().contains(ownId));
        } finally {
            QuarkusTransaction.requiringNew().run(() -> {
                Kunde kunde = Kunde.findById(ownId);
                kunde.doiStatus = null;
                kunde.doiDeadline = null;
                kunde.doiExpiredAt = null;
            });
        }
    }
}
