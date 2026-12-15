package at.papo.partnerportal.customer;

import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.support.CustomerJson;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.OrderConfirmations;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import jakarta.inject.Inject;

import java.time.LocalDate;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@QuarkusTest
class KundeResourceTest {

    @Inject
    KeycloakTestTokens tokens;

    @Inject
    KundeService kundeService;

    private static final String VALID_ADDRESS = "{\"street\":\"Musterweg\",\"postalCode\":\"4020\",\"city\":\"Linz\",\"country\":\"AT\"}";
    // E-mail and the four checkboxes are mandatory on creation (add-customer-double-opt-in).
    private static final String MAIL_AND_AUTH = ",\"email\":\"kunde@example.at\"," + CustomerJson.MASTER + "\"authorization\":{\"authorization\":true,"
            + "\"privacy\":true,\"withdrawal\":true,\"terms\":true}";

    // Orders need a DOI-confirmed customer.
    private static void confirm(Number id) {
        QuarkusTransaction.requiringNew().run(() -> Kunde.<Kunde>findById(id.longValue()).doiStatus = DoiStatus.BESTAETIGT);
    }

    private Partner partner(String number) {
        return Partner.<Partner>find("partnerNumber", number).firstResult();
    }

    private long customerCount() {
        return Kunde.count();
    }

    private String invalidAddress(String blankField) {
        return "{\"street\":\"" + (blankField.equals("street") ? " " : "Musterweg 3")
                + "\",\"postalCode\":\"" + (blankField.equals("postalCode") ? " " : "4020")
                + "\",\"city\":\"" + (blankField.equals("city") ? " " : "Linz")
                + "\",\"country\":\"" + (blankField.equals("country") ? " " : "AT") + "\"}";
    }

    @Test
    void partnerCreatesAndListsOwnCustomer() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");

        given().auth().oauth2(token).contentType("application/json")
                .body("{\"lastName\":\"Gruber\",\"address\":{\"street\":\"Musterweg\","
                        + "\"postalCode\":\"4020\",\"city\":\"Linz\",\"country\":\"AT\"}" + MAIL_AND_AUTH + "}")
                .when().post("/api/partner/customers")
                .then().statusCode(200)
                .body("lastName", is("Gruber"));

        given().auth().oauth2(token)
                .when().get("/api/partner/customers")
                .then().statusCode(200)
                .body("find { it.lastName == 'Gruber' }.address.street", is("Musterweg"));
    }

    @Test
    void kundeWithoutOrdersHasNullLastOrderDate() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");

        given().auth().oauth2(token).contentType("application/json")
                .body("{\"lastName\":\"Ohne Bestellung\",\"address\":{\"street\":\"Musterweg\","
                        + "\"postalCode\":\"4020\",\"city\":\"Linz\",\"country\":\"AT\"}" + MAIL_AND_AUTH + "}")
                .when().post("/api/partner/customers")
                .then().statusCode(200)
                .body("lastOrderDate", nullValue());

        given().auth().oauth2(token)
                .when().get("/api/partner/customers")
                .then().statusCode(200)
                .body("find { it.lastName == 'Ohne Bestellung' }.lastOrderDate", nullValue());
    }

    @Test
    void kundeWithOrderHasTodaysLastOrderDate() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");
        long productId = Product.<Product>find("name", "Akkuschrauber 18V Set").firstResult().id;

        Number kundeId = given().auth().oauth2(token).contentType("application/json")
                .body("{\"lastName\":\"Mit Bestellung\",\"address\":{\"street\":\"Musterweg\","
                        + "\"postalCode\":\"4020\",\"city\":\"Linz\",\"country\":\"AT\"}" + MAIL_AND_AUTH + "}")
                .when().post("/api/partner/customers")
                .then().statusCode(200)
                .extract().path("id");
        confirm(kundeId);

        given().auth().oauth2(token).contentType("application/json")
                .body(OrderConfirmations.confirm(token, "{\"kundeId\":" + kundeId + ",\"items\":[{\"productId\":" + productId + ",\"quantity\":1}]}"))
                .when().post("/api/partner/orders")
                .then().statusCode(200);

        given().auth().oauth2(token)
                .when().get("/api/partner/customers")
                .then().statusCode(200)
                .body("find { it.lastName == 'Mit Bestellung' }.lastOrderDate", is(LocalDate.now().toString()));
    }

    @Test
    void createWithoutLastNameIsRejected() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");

        given().auth().oauth2(token).contentType("application/json")
                .body("{\"address\":{\"street\":\"Musterweg\",\"postalCode\":\"4020\","
                        + "\"city\":\"Linz\",\"country\":\"Österreich\"}}")
                .when().post("/api/partner/customers")
                .then().statusCode(400);
    }

    @Test
    void httpCreationAndListRemainPartnerScoped() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");
        long foreignId = QuarkusTransaction.requiringNew().call(() -> {
            Kunde foreign = new Kunde();
            foreign.ownerPartner = partner("P-1002");
            foreign.lastName = "P1002-Nur-Test";
            foreign.address = new at.papo.partnerportal.common.Address("Testweg 1", "4020", "Linz", "Österreich");
            foreign.persist();
            return foreign.id;
        });
        try {
            given().auth().oauth2(token).when().get("/api/partner/customers")
                    .then().statusCode(200).body("id", org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem((int) foreignId)));

            Number createdId = given().auth().oauth2(token).contentType("application/json")
                    .body("{\"lastName\":\"P1-HTTP-Test\",\"address\":" + VALID_ADDRESS + MAIL_AND_AUTH + "}")
                    .when().post("/api/partner/customers").then().statusCode(200).extract().path("id");
            try {
                QuarkusTransaction.requiringNew().run(() -> {
                    Kunde created = Kunde.findById(createdId.longValue());
                    assertEquals("PARTNER-DEMO", created.ownerPartner.partnerNumber);
                    assertFalse(kundeService.listForPartner(partner("P-1002")).stream()
                            .anyMatch(k -> k.id().equals(createdId.longValue())));
                });
            } finally {
                QuarkusTransaction.requiringNew().run(() -> {
                    at.papo.partnerportal.doi.CustomerDoiToken.delete("kunde.id", createdId.longValue());
                    at.papo.partnerportal.mail.CustomerEmail.delete("kunde.id", createdId.longValue());
                    Kunde.deleteById(createdId.longValue());
                });
            }
        } finally {
            QuarkusTransaction.requiringNew().run(() -> Kunde.deleteById(foreignId));
        }
    }

    @Test
    void customerEndpointRejectsWrongRolesInactivePartnerAndInvalidAddresses() {
        String partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
        String companyToken = tokens.tokenFor("company-demo", "company-demo");
        for (String method : new String[] { "get", "post" }) {
            if (method.equals("get")) {
                given().when().get("/api/partner/customers").then().statusCode(401);
                given().auth().oauth2(companyToken).when().get("/api/partner/customers").then().statusCode(403);
            } else {
                given().contentType("application/json").body("{\"lastName\":\"Test\",\"address\":" + VALID_ADDRESS + MAIL_AND_AUTH + "}").when().post("/api/partner/customers").then().statusCode(401);
                given().auth().oauth2(companyToken).contentType("application/json").body("{\"lastName\":\"Test\",\"address\":" + VALID_ADDRESS + MAIL_AND_AUTH + "}").when().post("/api/partner/customers").then().statusCode(403);
            }
        }
        for (String field : new String[] { "street", "postalCode", "city", "country" }) {
            long before = customerCount();
            given().auth().oauth2(partnerToken).contentType("application/json")
                    .body("{\"lastName\":\"Test\",\"address\":" + invalidAddress(field) + MAIL_AND_AUTH + "}")
                    .when().post("/api/partner/customers").then().statusCode(400);
            assertEquals(before, customerCount());
        }
        boolean active = QuarkusTransaction.requiringNew().call(() -> partner("PARTNER-DEMO").active);
        QuarkusTransaction.requiringNew().run(() -> partner("PARTNER-DEMO").active = false);
        try {
            long before = customerCount();
            given().auth().oauth2(partnerToken).contentType("application/json")
                    .body("{\"lastName\":\"Inaktiv\",\"address\":" + VALID_ADDRESS + MAIL_AND_AUTH + "}")
                    .when().post("/api/partner/customers").then().statusCode(403);
            assertEquals(before, customerCount());
        } finally {
            QuarkusTransaction.requiringNew().run(() -> partner("PARTNER-DEMO").active = active);
        }
    }

    private Number createCustomer(String token, String lastName) {
        return given().auth().oauth2(token).contentType("application/json")
                .body("{\"lastName\":\"" + lastName + "\",\"email\":\"eva@example.at\"," + CustomerJson.MASTER
                        + "\"address\":" + VALID_ADDRESS + ",\"authorization\":{\"authorization\":true,"
                        + "\"privacy\":true,\"withdrawal\":true,\"terms\":true}}")
                .when().post("/api/partner/customers")
                .then().statusCode(200).extract().path("id");
    }

    @Test
    void partnerUpdatesOwnCustomerAndExistingOrderShowsNewData() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");
        long productId = Product.<Product>find("name", "Akkuschrauber 18V Set").firstResult().id;
        Number id = createCustomer(token, "Vor Änderung");
        confirm(id);
        given().auth().oauth2(token).contentType("application/json")
                .body(OrderConfirmations.confirm(token, "{\"kundeId\":" + id + ",\"items\":[{\"productId\":" + productId + ",\"quantity\":1}]}"))
                .when().post("/api/partner/orders").then().statusCode(200);

        given().auth().oauth2(token).contentType("application/json")
                .body("{\"lastName\":\"Größbacher\",\"address\":{\"street\":\"Hauptstraße\","
                        + "\"postalCode\":\"8010\",\"city\":\"Graz\",\"country\":\"AT\"},"
                        + CustomerJson.MASTER.replace("0732 123456", "0316 654321") + "\"email\":\"eva@example.at\"}")
                .when().put("/api/partner/customers/" + id)
                .then().statusCode(200)
                .body("lastName", is("Größbacher"))
                .body("address.street", is("Hauptstraße"))
                .body("firstName", is("Eva"))
                .body("email", is("eva@example.at"))
                .body("doiStatus", is("BESTAETIGT"))
                .body("phone", is("0316 654321"))
                .body("lastOrderDate", is(LocalDate.now().toString()));

        given().auth().oauth2(token)
                .when().get("/api/partner/orders")
                .then().statusCode(200)
                .body("find { it.kunde.id == " + id + " }.kunde.lastName", is("Größbacher"))
                .body("find { it.kunde.id == " + id + " }.kunde.address.city", is("Graz"));
    }

    @Test
    void updateWithMissingRequiredDataIsRejectedAndKeepsData() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");
        Number id = createCustomer(token, "Bleibt Gleich");

        given().auth().oauth2(token).contentType("application/json")
                .body("{\"address\":" + VALID_ADDRESS + "}")
                .when().put("/api/partner/customers/" + id).then().statusCode(400);
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"lastName\":\"Neu\",\"email\":\"eva@example.at\"," + CustomerJson.MASTER + "\"address\":" + invalidAddress("city") + "}")
                .when().put("/api/partner/customers/" + id).then().statusCode(400);

        QuarkusTransaction.requiringNew().run(() -> {
            Kunde unchanged = Kunde.findById(id.longValue());
            assertEquals("Bleibt Gleich", unchanged.lastName);
            assertEquals("Linz", unchanged.address.city);
            assertEquals("Eva", unchanged.firstName);
        });
    }

    @Test
    void updateOfForeignOrUnknownCustomerIsNotFound() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");
        long foreignId = QuarkusTransaction.requiringNew().call(() -> {
            Kunde foreign = new Kunde();
            foreign.ownerPartner = partner("P-1002");
            foreign.lastName = "Fremd";
            foreign.address = new at.papo.partnerportal.common.Address("Testweg 1", "4020", "Linz", "Österreich");
            foreign.persist();
            return foreign.id;
        });
        try {
            for (long id : new long[] { foreignId, 999_999_999L }) {
                given().auth().oauth2(token).contentType("application/json")
                        .body("{\"lastName\":\"Übernommen\",\"email\":\"a@example.at\"," + CustomerJson.MASTER + "\"address\":" + VALID_ADDRESS + "}")
                        .when().put("/api/partner/customers/" + id)
                        .then().statusCode(404)
                        .body("message", is("Kunde nicht gefunden."));
            }
            QuarkusTransaction.requiringNew().run(() ->
                    assertEquals("Fremd", Kunde.<Kunde>findById(foreignId).lastName));
        } finally {
            QuarkusTransaction.requiringNew().run(() -> Kunde.deleteById(foreignId));
        }
    }

    @Test
    void updateRejectsWrongRolesAndInactivePartner() {
        String partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
        String companyToken = tokens.tokenFor("company-demo", "company-demo");
        Number id = createCustomer(partnerToken, "Rollentest");
        String body = "{\"lastName\":\"Geändert\",\"email\":\"eva@example.at\"," + CustomerJson.MASTER + "\"address\":" + VALID_ADDRESS + "}";

        given().contentType("application/json").body(body)
                .when().put("/api/partner/customers/" + id).then().statusCode(401);
        given().auth().oauth2(companyToken).contentType("application/json").body(body)
                .when().put("/api/partner/customers/" + id).then().statusCode(403);

        boolean active = QuarkusTransaction.requiringNew().call(() -> partner("PARTNER-DEMO").active);
        QuarkusTransaction.requiringNew().run(() -> partner("PARTNER-DEMO").active = false);
        try {
            given().auth().oauth2(partnerToken).contentType("application/json").body(body)
                    .when().put("/api/partner/customers/" + id).then().statusCode(403);
        } finally {
            QuarkusTransaction.requiringNew().run(() -> partner("PARTNER-DEMO").active = active);
        }
        QuarkusTransaction.requiringNew().run(() ->
                assertEquals("Rollentest", Kunde.<Kunde>findById(id.longValue()).lastName));
    }
}
