package at.papo.partnerportal.order;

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

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

// order-management "Order storage" (design D12): commission model, Fachbereich and
// "Einschulung erforderlich" as they were at ordering time.
@QuarkusTest
class OrderLineSnapshotTest {

    @Inject
    KeycloakTestTokens tokens;

    // Enablements on partner-demo would leak into catalogue counts of other test classes.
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

    private int area;
    private int model;

    private String body(String number, String instruction, boolean withAreaAndModel) {
        return "{\"name\":\"Snapshot " + number + "\",\"articleNumber\":\"" + number + "\",\"productGroup\":\"A\","
                + "\"netPrice\":10,\"requiresInstruction\":\"" + instruction + "\""
                + (withAreaAndModel ? ",\"specialistAreaId\":" + area + ",\"commissionModelId\":" + model : "") + "}";
    }

    private int article(String instruction) {
        String number = "SNP-" + UUID.randomUUID().toString().substring(0, 8);
        int id = given().auth().oauth2(company()).contentType("application/json").body(body(number, instruction, true))
                .when().post("/api/company/products").then().statusCode(200).extract().path("id");
        long partnerId = QuarkusTransaction.requiringNew().call(() ->
                Partner.<Partner>find("partnerNumber", "PARTNER-DEMO").firstResult().id);
        given().auth().oauth2(company()).when().put("/api/company/partners/" + partnerId + "/products/" + id)
                .then().statusCode(204);
        enabled.add(new long[] {partnerId, id});
        return id;
    }

    private long order(int product) {
        String token = tokens.tokenFor("partner-demo", "partner-demo");
        return given().auth().oauth2(token).contentType("application/json")
                .body(OrderConfirmations.confirm(token, "{\"kundeId\":" + TestCustomers.confirmed("PARTNER-DEMO", "Snapshot")
                        + ",\"items\":[{\"productId\":" + product + ",\"quantity\":1}]}"))
                .when().post("/api/partner/orders").then().statusCode(200).extract().jsonPath().getLong("id");
    }

    private static OrderItem line(long orderId) {
        return QuarkusTransaction.requiringNew().call(() -> {
            OrderItem item = OrderItem.<OrderItem>find("order.id", orderId).firstResult();
            if (item.specialistArea != null) {
                item.specialistArea.code.length();
            }
            return item;
        });
    }

    @Test
    void lineKeepsOrderTimeFactsForYesNoAndOpen() {
        String code = "S" + (System.nanoTime() % 100000);
        area = given().auth().oauth2(company()).contentType("application/json")
                .body("{\"code\":\"" + code + "\",\"name\":\"Snapshotbereich " + code + "\"}")
                .when().post("/api/company/specialist-areas").then().statusCode(200).extract().path("id");
        model = TestCommission.model(company(), "SNP-" + code, "10");

        int yes = article("JA");
        long yesOrder = order(yes);
        OrderItem yesLine = line(yesOrder);
        assertEquals(Boolean.TRUE, yesLine.requiresInstructionSnapshot);
        assertEquals((long) area, yesLine.specialistArea.id);
        assertEquals("SNP-" + code, yesLine.commissionModelCode);

        assertEquals(Boolean.FALSE, line(order(article("NEIN"))).requiresInstructionSnapshot);
        // Open stays open, not "no".
        assertNull(line(order(article("OFFEN"))).requiresInstructionSnapshot);

        // A later article change leaves the stored line unchanged.
        String number = given().auth().oauth2(company()).when().get("/api/company/products/" + yes)
                .then().extract().path("articleNumber");
        given().auth().oauth2(company()).contentType("application/json").body(body(number, "NEIN", false))
                .when().put("/api/company/products/" + yes).then().statusCode(200);
        OrderItem after = line(yesOrder);
        assertEquals(Boolean.TRUE, after.requiresInstructionSnapshot);
        assertEquals((long) area, after.specialistArea.id);
        assertEquals("SNP-" + code, after.commissionModelCode);
    }
}
