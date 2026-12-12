package at.papo.partnerportal.order;

import at.papo.partnerportal.doi.LegalVersions;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.OrderConfirmations;
import at.papo.partnerportal.support.TestCompanies;
import at.papo.partnerportal.support.TestCustomers;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

// order-legal-confirmation spec: texts for both roles and the company-only display (task 2.5).
@QuarkusTest
class OrderConfirmationTextsTest {

    @Inject
    KeycloakTestTokens tokens;

    @Test
    void bothRolesGetTheTextsOfTheirOwnCompany() {
        String saved = QuarkusTransaction.requiringNew().call(() -> TestCompanies.two().legalAgb);
        String agbTwo = "AGB Firma zwei " + UUID.randomUUID();
        try {
            QuarkusTransaction.requiringNew().run(() -> TestCompanies.two().legalAgb = agbTwo);
            for (String[] login : new String[][] {{"partner-demo", "partner-demo"}, {"company-demo", "company-demo"}}) {
                given().auth().oauth2(tokens.tokenFor(login[0], login[1]))
                        .when().get("/api/order-confirmation-texts")
                        .then().statusCode(200)
                        .body("noticeText", is(LegalVersions.ORDER_NOTICE_TEXT))
                        .body("foreignAddressText", is("Ich bestätige, dass ich zur Bestellung an eine fremde Adresse berechtigt bin."))
                        .body("withdrawalText", is("Der Endkunde wurde über die Widerrufsbelehrung informiert."))
                        .body("termsText", is("Der Endkunde hat die AGB akzeptiert."))
                        .body("noticeTextVersion", is(LegalVersions.ORDER_NOTICE_TEXT_VERSION))
                        .body("terms.version", is(LegalVersions.PLACEHOLDER))
                        .body("terms.placeholder", is(true))
                        .body("terms.text", nullValue())
                        .body("placeholderNotice", is(LegalVersions.PLACEHOLDER_NOTICE));
            }
            given().auth().oauth2(tokens.tokenFor("company-zwei", "company-zwei"))
                    .when().get("/api/order-confirmation-texts")
                    .then().statusCode(200)
                    .body("terms.version", is(LegalVersions.of(agbTwo)))
                    .body("terms.text", is(agbTwo))
                    .body("terms.placeholder", is(false));
        } finally {
            QuarkusTransaction.requiringNew().run(() -> TestCompanies.two().legalAgb = saved);
        }
        given().when().get("/api/order-confirmation-texts").then().statusCode(401);
    }

    @Test
    void onlyTheCompanySeesTheConfirmation() {
        String partner = tokens.tokenFor("partner-demo", "partner-demo");
        String company = tokens.tokenFor("company-demo", "company-demo");
        long kundeId = TestCustomers.confirmed("PARTNER-DEMO", "Anzeige-" + UUID.randomUUID());
        long product = OrderConfirmationTest.productId("Akkuschrauber 18V Set");
        int orderId = given().auth().oauth2(partner).contentType("application/json")
                .body(OrderConfirmationTest.partnerBody(kundeId, product, OrderConfirmations.json(partner)))
                .when().post("/api/partner/orders")
                .then().statusCode(200)
                .body("confirmation", nullValue())
                .extract().path("id");

        given().auth().oauth2(partner).when().get("/api/partner/orders")
                .then().statusCode(200)
                .body("find { it.id == " + orderId + " }.confirmation", nullValue());
        given().auth().oauth2(company).when().get("/api/company/orders")
                .then().statusCode(200)
                .body("find { it.id == " + orderId + " }.confirmation.actorRole", is("PARTNER"))
                .body("find { it.id == " + orderId + " }.confirmation.login", is("partner-demo"))
                .body("find { it.id == " + orderId + " }.confirmation.confirmedAt", notNullValue())
                .body("find { it.id == " + orderId + " }.confirmation.termsVersion", is(LegalVersions.PLACEHOLDER))
                .body("find { it.id == " + orderId + " }.confirmation.noticeTextVersion",
                        is(LegalVersions.ORDER_NOTICE_TEXT_VERSION));
        given().auth().oauth2(company).when().put("/api/company/orders/" + orderId + "/seen")
                .then().statusCode(200)
                .body("confirmation.actorRole", is("PARTNER"));
    }
}
