package at.papo.partnerportal.customer;

import at.papo.partnerportal.doi.CustomerDeletionLog;
import at.papo.partnerportal.doi.CustomerDoiToken;
import at.papo.partnerportal.mail.CustomerEmail;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.OrderConfirmations;
import at.papo.partnerportal.support.TestCustomers;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

// customer-management spec "Partner can delete an end customer without orders".
@QuarkusTest
class KundeDeleteTest {

    private static final String CREATE = "{\"lastName\":\"Löschmich\",\"email\":\"loeschmich@example.at\","
            + "\"address\":{\"street\":\"Musterweg\",\"postalCode\":\"4020\",\"city\":\"Linz\","
            + "\"country\":\"AT\"}," + at.papo.partnerportal.support.CustomerJson.MASTER + "\"authorization\":{\"authorization\":true,\"privacy\":true,"
            + "\"withdrawal\":true,\"terms\":true}}";

    @Inject
    KeycloakTestTokens tokens;

    @Test
    void partnerDeletesOwnCustomerWithoutOrdersIncludingTokensAndMails() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");
        long id = given().auth().oauth2(token).contentType("application/json").body(CREATE)
                .when().post("/api/partner/customers")
                .then().statusCode(200).extract().jsonPath().getLong("id");

        given().auth().oauth2(token).when().delete("/api/partner/customers/" + id).then().statusCode(204);

        QuarkusTransaction.requiringNew().run(() -> {
            assertNull(Kunde.findById(id));
            assertEquals(0, CustomerDoiToken.count("kunde.id", id));
            assertEquals(0, CustomerEmail.count("kunde.id", id));
            CustomerDeletionLog entry = CustomerDeletionLog.find("kundeId", id).firstResult();
            assertNotNull(entry);
            assertEquals(CustomerDeletionLog.Step.MANUAL, entry.step);
            assertEquals(DoiStatus.OFFEN, entry.previousStatus);
        });
        given().auth().oauth2(token).when().get("/api/partner/customers")
                .then().statusCode(200).body("find { it.id == " + id + " }", is((Object) null));
    }

    @Test
    void customerWithOrdersCannotBeDeleted() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");
        long id = TestCustomers.confirmed("PARTNER-DEMO", "Mit Bestellung");
        long productId = QuarkusTransaction.requiringNew().call(() ->
                Product.<Product>find("name", "Akkuschrauber 18V Set").firstResult().id);
        given().auth().oauth2(token).contentType("application/json")
                .body(OrderConfirmations.confirm(token, "{\"kundeId\":" + id + ",\"items\":[{\"productId\":" + productId + ",\"quantity\":1}]}"))
                .when().post("/api/partner/orders").then().statusCode(200);

        given().auth().oauth2(token).when().delete("/api/partner/customers/" + id)
                .then().statusCode(409)
                .body("message", is("Endkunden mit Bestellungen können nicht gelöscht werden."));
        QuarkusTransaction.requiringNew().run(() -> assertNotNull(Kunde.findById(id)));
    }

    @Test
    void foreignCustomerAnswers404AndCompanyIsForbidden() {
        long foreign = TestCustomers.confirmed("P-1002", "Fremdkunde");
        given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo"))
                .when().delete("/api/partner/customers/" + foreign).then().statusCode(404);
        given().auth().oauth2(tokens.tokenFor("company-demo", "company-demo"))
                .when().delete("/api/partner/customers/" + foreign).then().statusCode(403);
        given().when().delete("/api/partner/customers/" + foreign).then().statusCode(401);
        QuarkusTransaction.requiringNew().run(() -> assertNotNull(Kunde.findById(foreign)));
    }
}
