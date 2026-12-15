package at.papo.partnerportal.mail;

import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.support.KeycloakTestTokens;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static at.papo.partnerportal.mail.OrderEmailTestSupport.order;
import static at.papo.partnerportal.mail.OrderEmailTestSupport.rows;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Readers use the order's customer snapshot, not the live customer (snapshot-order-addresses D2).
@QuarkusTest
class OrderSnapshotReadersTest {

    @Inject
    KeycloakTestTokens tokens;

    @Test
    void customerEditAfterOrderLeavesDetailMailAndCsvUnchanged() {
        String partner = tokens.tokenFor("partner-demo", "partner-demo");
        String lastName = "Snap" + UUID.randomUUID().toString().substring(0, 6);
        long id = order(partner, lastName, "snap@example.at").then().statusCode(200)
                .extract().jsonPath().getLong("id");

        QuarkusTransaction.requiringNew().run(() -> {
            Kunde kunde = Kunde.find("lastName", lastName).firstResult();
            kunde.lastName = "Geändert";
            kunde.address.city = "Wels";
        });

        given().auth().oauth2(partner).when().get("/api/partner/orders").then().statusCode(200)
                .body("find { it.id == " + id + " }.customer.displayName", is("Jürgen " + lastName))
                .body("find { it.id == " + id + " }.customer.billingAddress.city", is("Linz"))
                .body("find { it.id == " + id + " }.customer.deliveryAddress.city", is("Linz"))
                .body("find { it.id == " + id + " }.priceZone", is("AT"));

        String text = QuarkusTransaction.requiringNew().call(() -> {
            OrderEmail email = OrderEmail.findById(rows(id).get(0).id);
            return OrderEmailContent.build(email, "snap@example.at", false, "http://localhost").getText();
        });
        assertTrue(text.contains("Jürgen " + lastName) && text.contains("4020 Linz"), text);
        assertFalse(text.contains("Geändert") || text.contains("Wels"), text);

        String csv = new String(given().auth().oauth2(tokens.tokenFor("company-demo", "company-demo"))
                .when().get("/api/company/orders/export").then().statusCode(200).extract().asByteArray(),
                StandardCharsets.UTF_8);
        assertTrue(csv.contains("Jürgen " + lastName), csv);
        assertFalse(csv.contains("Jürgen Geändert"), csv);
    }
}
