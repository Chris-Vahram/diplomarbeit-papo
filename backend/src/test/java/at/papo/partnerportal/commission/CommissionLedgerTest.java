package at.papo.partnerportal.commission;

import at.papo.partnerportal.customer.DoiStatus;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.OrderConfirmations;
import at.papo.partnerportal.support.TestCommission;
import at.papo.partnerportal.support.TestCustomers;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;

// commission-ledger spec "Order books one sales movement per line".
@QuarkusTest
class CommissionLedgerTest {

    @Inject
    KeycloakTestTokens tokens;

    // Enablements on partner-demo would leak into catalogue counts of later test classes.
    private final List<long[]> enabled = new ArrayList<>();

    @AfterEach
    void disableArticles() {
        for (long[] pair : enabled) {
            given().auth().oauth2(company()).when().delete("/api/company/partners/" + pair[0] + "/products/" + pair[1])
                    .then().statusCode(204);
        }
        enabled.clear();
    }

    private String company() {
        return tokens.tokenFor("company-demo", "company-demo");
    }

    private String partner() {
        return tokens.tokenFor("partner-demo", "partner-demo");
    }

    private int article(String net, String pp, String qp, Integer model) {
        String number = "LED-" + UUID.randomUUID().toString().substring(0, 8);
        int id = given().auth().oauth2(company()).contentType("application/json")
                .body("{\"name\":\"Ledger " + number + "\",\"articleNumber\":\"" + number + "\",\"productGroup\":\"A\","
                        + "\"netPrice\":" + net + ",\"pp\":" + pp + ",\"qp\":" + qp + ",\"commissionModelId\":" + model + "}")
                .when().post("/api/company/products").then().statusCode(200).extract().path("id");
        long partnerId = QuarkusTransaction.requiringNew().call(() ->
                Partner.<Partner>find("partnerNumber", "PARTNER-DEMO").firstResult().id);
        given().auth().oauth2(company()).when().put("/api/company/partners/" + partnerId + "/products/" + id)
                .then().statusCode(204);
        enabled.add(new long[] {partnerId, id});
        return id;
    }

    private static List<CommissionMovement> movements(long orderId) {
        return QuarkusTransaction.requiringNew().call(() ->
                CommissionMovement.<CommissionMovement>list("order.id = ?1 order by orderItem.id", orderId));
    }

    @Test
    void mixedModelsNetPriceIrrelevantAndArticleWithoutModel() {
        int vital = TestCommission.model(company(), "LED-VITAL", "20");
        int physio = TestCommission.model(company(), "LED-PHYSIO", "5");
        // Same PP and model, different net prices -> same amount.
        int cheap = article("10", "12.50", "10", vital);
        int expensive = article("99", "12.50", "10", vital);
        int other = article("10", "40", "4", physio);
        int none = article("10", "10", "5", null);
        String token = partner();
        long kunde = TestCustomers.confirmed("PARTNER-DEMO", "Ledger");
        long orderId = given().auth().oauth2(token).contentType("application/json")
                .body(OrderConfirmations.confirm(token, "{\"kundeId\":" + kunde + ",\"items\":["
                        + "{\"productId\":" + cheap + ",\"quantity\":2},{\"productId\":" + expensive + ",\"quantity\":2},"
                        + "{\"productId\":" + other + ",\"quantity\":1},{\"productId\":" + none + ",\"quantity\":1}]}"))
                .when().post("/api/partner/orders").then().statusCode(200)
                // 5.00 + 5.00 + 2.00 + 0.00
                .body("commissionValue", is(12.0f)).body("commissionProvisional", is(true))
                .extract().jsonPath().getLong("id");
        List<CommissionMovement> lines = movements(orderId);
        assertEquals(4, lines.size());
        assertEquals(0, new BigDecimal("25.00").compareTo(lines.get(0).pp));
        assertEquals(0, new BigDecimal("5.00").compareTo(lines.get(0).amount));
        assertEquals(0, lines.get(0).amount.compareTo(lines.get(1).amount));
        assertEquals("LED-PHYSIO", lines.get(2).modelCode);
        assertEquals(0, new BigDecimal("5.00").compareTo(lines.get(2).ratePercent));
        assertEquals(0, new BigDecimal("2.00").compareTo(lines.get(2).amount));
        // Without model: PP and QP booked, rate and amount 0.
        assertEquals(0, new BigDecimal("10.00").compareTo(lines.get(3).pp));
        assertEquals(0, new BigDecimal("5.00").compareTo(lines.get(3).qp));
        assertEquals(0, BigDecimal.ZERO.compareTo(lines.get(3).ratePercent));
        assertEquals(0, BigDecimal.ZERO.compareTo(lines.get(3).amount));
        lines.forEach(movement -> {
            assertEquals(CommissionMovement.Kind.SALE, movement.kind);
            assertEquals(CommissionMovement.Account.PARTNER, movement.account);
            assertEquals(CommissionMovement.Status.VORLAEUFIG, movement.status);
        });
    }

    @Test
    void modelWithoutRateBooksZero() {
        int model = given().auth().oauth2(company()).contentType("application/json")
                .body("{\"code\":\"LED-NORATE\",\"name\":\"Ohne Satz\"}")
                .when().post("/api/company/commission-models").then().statusCode(200).extract().path("id");
        int product = article("10", "30", "3", model);
        String token = partner();
        long orderId = given().auth().oauth2(token).contentType("application/json")
                .body(OrderConfirmations.confirm(token, "{\"kundeId\":" + TestCustomers.confirmed("PARTNER-DEMO", "Ohnesatz")
                        + ",\"items\":[{\"productId\":" + product + ",\"quantity\":1}]}"))
                .when().post("/api/partner/orders").then().statusCode(200).body("commissionValue", is(0.0f))
                .extract().jsonPath().getLong("id");
        assertEquals(0, BigDecimal.ZERO.compareTo(movements(orderId).get(0).amount));
    }

    @Test
    void rejectedOrderBooksNothing() {
        int model = TestCommission.model(company(), "LED-REJECT", "10");
        int product = article("10", "30", "3", model);
        long before = QuarkusTransaction.requiringNew().call(() -> CommissionMovement.count());
        String token = partner();
        long pending = TestCustomers.withStatus("PARTNER-DEMO", "Offen", "offen-" + UUID.randomUUID() + "@example.at",
                DoiStatus.OFFEN);
        given().auth().oauth2(token).contentType("application/json")
                .body(OrderConfirmations.confirm(token, "{\"kundeId\":" + pending
                        + ",\"items\":[{\"productId\":" + product + ",\"quantity\":1}]}"))
                .when().post("/api/partner/orders").then().statusCode(409);
        // Missing confirmation ticks.
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"kundeId\":" + TestCustomers.confirmed("PARTNER-DEMO", "Ohnehaken")
                        + ",\"items\":[{\"productId\":" + product + ",\"quantity\":1}]}")
                .when().post("/api/partner/orders").then().statusCode(400);
        assertEquals(before, QuarkusTransaction.requiringNew().call(() -> CommissionMovement.count()));
    }

    // design D6: an order without movements keeps its legacy record as commission everywhere.
    @Test
    void legacyRecordStaysTheCommissionOfItsOrder() {
        int product = article("10", "30", "3", null);
        String token = partner();
        long orderId = given().auth().oauth2(token).contentType("application/json")
                .body(OrderConfirmations.confirm(token, "{\"kundeId\":" + TestCustomers.confirmed("PARTNER-DEMO", "Altbestand")
                        + ",\"items\":[{\"productId\":" + product + ",\"quantity\":1}]}"))
                .when().post("/api/partner/orders").then().statusCode(200).extract().jsonPath().getLong("id");
        QuarkusTransaction.requiringNew().run(() -> {
            CommissionMovement.delete("order.id", orderId);
            at.papo.partnerportal.order.Order order = at.papo.partnerportal.order.Order.findById(orderId);
            CommissionRecord record = new CommissionRecord();
            record.order = order;
            record.partner = order.partner;
            record.orderValue = order.netValue;
            record.commissionPercentUsed = new BigDecimal("10.00");
            record.commissionValue = new BigDecimal("1.00");
            record.persist();
        });
        given().auth().oauth2(token).when().get("/api/partner/orders").then().statusCode(200)
                .body("find { it.id == " + orderId + " }.commissionValue", is(1.0f))
                .body("find { it.id == " + orderId + " }.commissionPercentUsed", is(10.0f))
                .body("find { it.id == " + orderId + " }.commissionProvisional", is(false));
        String csv = given().auth().oauth2(company()).when().get("/api/company/commissions/export")
                .then().statusCode(200).extract().asString();
        assertEquals(true, csv.contains(";\"" + orderId + "\";\"Altbestand\";\"\";\"\";\"10,00\";"));
        String orders = given().auth().oauth2(company()).when().get("/api/company/orders/export")
                .then().statusCode(200).extract().asString();
        assertEquals(true, orders.contains("\"10,00\";\"1,00\""));
    }
}
