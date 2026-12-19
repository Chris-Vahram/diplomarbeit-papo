package at.papo.partnerportal.career;

import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.OrderConfirmations;
import at.papo.partnerportal.support.TestCommission;
import at.papo.partnerportal.support.TestCustomers;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

// career-levels "Automatic promotion by QP", commission-ledger corrections and views, bonus pool.
// Runs in company two with partners of its own; levels and level assignments are reset afterwards.
@QuarkusTest
class PromotionAndLedgerResourceTest {

    private static final String ADDRESS = "{\"street\":\"Teststraße 1\",\"postalCode\":\"4020\",\"city\":\"Linz\","
            + "\"country\":\"Österreich\"}";
    private static final String TAX = "{\"country\":\"AT\",\"type\":\"VAT_ID\",\"value\":\"ATU12345678\"}";

    @Inject
    KeycloakTestTokens tokens;

    private final List<Integer> partners = new ArrayList<>();
    private final List<Integer> levels = new ArrayList<>();

    private String zwei() {
        return tokens.tokenFor("company-zwei", "company-zwei");
    }

    private String demo() {
        return tokens.tokenFor("company-demo", "company-demo");
    }

    @AfterEach
    void reset() {
        String token = zwei();
        int lowest = given().auth().oauth2(token).when().get("/api/company/career-levels")
                .then().extract().path("[0].id");
        for (int partner : partners) {
            String current = given().auth().oauth2(token).when().get("/api/company/partners/" + partner)
                    .then().extract().path("careerLevelName");
            if (!"Stufe 1".equals(current)) {
                given().auth().oauth2(token).contentType("application/json")
                        .body("{\"levelId\":" + lowest + ",\"reason\":\"Testende\"}")
                        .when().put("/api/company/partners/" + partner + "/career-level").then().statusCode(200);
            }
        }
        for (int i = levels.size() - 1; i >= 0; i--) {
            given().auth().oauth2(token).when().delete("/api/company/career-levels/" + levels.get(i))
                    .then().statusCode(204);
        }
        partners.clear();
        levels.clear();
    }

    private int partner() {
        int id = given().auth().oauth2(zwei()).contentType("application/json")
                .body("{\"partnerNumber\":\"PRM-" + System.nanoTime() + "\",\"firstName\":\"Aufstieg\",\"lastName\":\"Test\","
                        + "\"address\":" + ADDRESS + ",\"taxIdentifier\":" + TAX + "}")
                .when().post("/api/company/partners").then().statusCode(200).extract().path("id");
        partners.add(id);
        return id;
    }

    private int level(int rank, String threshold) {
        int id = given().auth().oauth2(zwei()).contentType("application/json")
                .body("{\"rank\":" + rank + ",\"name\":\"Aufstieg " + rank + "\",\"qpThreshold\":" + threshold + "}")
                .when().post("/api/company/career-levels").then().statusCode(200).extract().path("id");
        levels.add(id);
        return id;
    }

    private static ValidatableResponse correct(String token, Object partner, String pp, String qp, String amount,
            String reason, Object reverses) {
        return given().auth().oauth2(token).contentType("application/json")
                .body("{\"partnerId\":" + partner + ",\"pp\":" + pp + ",\"qp\":" + qp + ",\"amount\":" + amount
                        + ",\"reason\":" + (reason == null ? "null" : "\"" + reason + "\"") + ",\"reversesId\":" + reverses + "}")
                .when().post("/api/company/commission-movements/corrections").then();
    }

    private String levelOf(int partner) {
        return given().auth().oauth2(zwei()).when().get("/api/company/partners/" + partner)
                .then().statusCode(200).extract().path("careerLevelName");
    }

    private int article(int model) {
        String number = "PRM-" + UUID.randomUUID().toString().substring(0, 8);
        return given().auth().oauth2(zwei()).contentType("application/json")
                .body("{\"name\":\"Aufstieg " + number + "\",\"articleNumber\":\"" + number + "\",\"productGroup\":\"A\","
                        + "\"netPrice\":10,\"pp\":10,\"qp\":150,\"commissionModelId\":" + model + "}")
                .when().post("/api/company/products").then().statusCode(200).extract().path("id");
    }

    private int order(int partner, int product) {
        String token = zwei();
        given().auth().oauth2(token).when().put("/api/company/partners/" + partner + "/products/" + product)
                .then().statusCode(204);
        long kunde = TestCustomers.confirmedFor(partner, "Aufstieg");
        return given().auth().oauth2(token).contentType("application/json")
                .body(OrderConfirmations.confirm(token, "{\"partnerId\":" + partner + ",\"kundeId\":" + kunde
                        + ",\"items\":[{\"productId\":" + product + ",\"quantity\":1}]}"))
                .when().post("/api/company/orders").then().statusCode(200).extract().path("id");
    }

    private void status(int order, String status) {
        given().auth().oauth2(zwei()).contentType("application/json").body("{\"status\":\"" + status + "\"}")
                .when().put("/api/company/orders/" + order + "/status").then().statusCode(200);
    }

    @Test
    void fulfilledOrdersAndCorrectionsPromoteNeverDemote() {
        String token = zwei();
        int model = TestCommission.model(token, "PRM-" + (System.nanoTime() % 100000), "10");
        int rankA = level(60, "1000");
        level(61, "5000");
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"salesPercent\":20,\"trainingBonusPercent\":0}")
                .when().put("/api/company/career-levels/" + rankA + "/rates/" + model).then().statusCode(200);
        int partner = partner();
        int product = article(model);

        correct(token, partner, "0", "900", "0", "Startpunkte", null).statusCode(200);
        int first = order(partner, product);
        status(first, "REVIEWED");
        // Submitted or reviewed orders do not count.
        given().auth().oauth2(token).when().get("/api/company/partners/" + partner).then()
                .body("careerLevelName", is("Stufe 1"));
        status(first, "FULFILLED");
        given().auth().oauth2(token).when().get("/api/company/partners/" + partner).then()
                .body("careerLevelName", is("Aufstieg 60"));
        given().auth().oauth2(token).when().get("/api/company/partners/" + partner + "/career-level/history").then()
                .body("[0].cause", is("AUTO")).body("[0].toLevelName", is("Aufstieg 60"));

        // The earlier order keeps its rate, the next one uses the new level's rate.
        int second = order(partner, product);
        given().auth().oauth2(token).when().get("/api/company/orders").then()
                .body("find { it.id == " + first + " }.commissionValue", is(1.0f))
                .body("find { it.id == " + second + " }.commissionValue", is(2.0f));

        // A negative correction never demotes.
        correct(token, partner, "0", "-5000", "0", "Rückbuchung Punkte", null).statusCode(200);
        org.junit.jupiter.api.Assertions.assertEquals("Aufstieg 60", levelOf(partner));
    }

    // Review fix: a manual demotion is not undone by the next booking; only a threshold above the
    // QP at the manual change promotes again.
    @Test
    void manualDemotionHoldsUntilAHigherThresholdIsCrossed() {
        String token = zwei();
        level(60, "1000");
        level(61, "5000");
        int partner = partner();
        correct(token, partner, "0", "1200", "0", "Übernahme aus Altsystem", null).statusCode(200);
        org.junit.jupiter.api.Assertions.assertEquals("Aufstieg 60", levelOf(partner));
        int lowest = given().auth().oauth2(token).when().get("/api/company/career-levels")
                .then().extract().path("[0].id");
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"levelId\":" + lowest + ",\"reason\":\"Verstoß gegen Vertriebsregeln\"}")
                .when().put("/api/company/partners/" + partner + "/career-level").then().statusCode(200);

        correct(token, partner, "0", "5", "0", "Nachbuchung", null).statusCode(200);
        org.junit.jupiter.api.Assertions.assertEquals("Stufe 1", levelOf(partner));

        correct(token, partner, "0", "4000", "0", "Nachbuchung groß", null).statusCode(200);
        org.junit.jupiter.api.Assertions.assertEquals("Aufstieg 61", levelOf(partner));
    }

    // Review fix: the first level is part of the history and cannot be chosen on create.
    @Test
    void newPartnerStartsAtLowestLevelWithHistoryEntry() {
        String token = zwei();
        int higher = level(60, "1000");
        int id = given().auth().oauth2(token).contentType("application/json")
                .body("{\"partnerNumber\":\"PRM-" + System.nanoTime() + "\",\"firstName\":\"Start\",\"lastName\":\"Test\","
                        + "\"address\":" + ADDRESS + ",\"taxIdentifier\":" + TAX + ",\"careerLevelId\":" + higher + "}")
                .when().post("/api/company/partners").then().statusCode(200).extract().path("id");
        partners.add(id);
        org.junit.jupiter.api.Assertions.assertEquals("Stufe 1", levelOf(id));
        given().auth().oauth2(token).when().get("/api/company/partners/" + id + "/career-level/history").then()
                .statusCode(200)
                .body("size()", is(1))
                .body("[0].cause", is("START"))
                .body("[0].toLevelName", is("Stufe 1"))
                .body("[0].changedBy", is("company-zwei"));
    }

    @Test
    void correctionCanSkipLevels() {
        level(60, "1000");
        level(61, "2000");
        int partner = partner();
        correct(zwei(), partner, "0", "2500", "0", "Übernahme aus Altsystem", null).statusCode(200);
        org.junit.jupiter.api.Assertions.assertEquals("Aufstieg 61", levelOf(partner));
    }

    @Test
    void correctionsAreValidatedAndListed() {
        String token = zwei();
        int partner = partner();
        int sale = correct(token, partner, "10", "5", "2.50", "Nachbuchung Messe", null).statusCode(200)
                .body("kind", is("CORRECTION")).body("status", is("VORLAEUFIG")).body("createdBy", is("company-zwei"))
                .extract().path("id");
        correct(token, partner, "0", "0", "-2.50", "Teilretoure Bestellung 123", sale).statusCode(200)
                .body("amount", is(-2.5f)).body("reversesId", is(sale));
        correct(token, partner, "0", "0", "0", "Leer", null).statusCode(400)
                .body("message", is("Bitte mindestens einen Wert angeben."));
        correct(token, partner, "0", "0", "1", "", null).statusCode(400)
                .body("message", is("Bitte einen Grund angeben."));
        // Foreign partner and foreign reference.
        correct(demo(), partner, "0", "0", "1", "Fremd", null).statusCode(404);
        int demoPartner = given().auth().oauth2(demo()).when().get("/api/company/partners")
                .then().extract().path("find { it.partnerNumber == 'PARTNER-DEMO' }.id");
        int foreign = correct(demo(), demoPartner, "0", "0", "0.01", "Referenz Firma eins", null).statusCode(200)
                .extract().path("id");
        correct(token, partner, "0", "0", "1", "Fremde Referenz", foreign).statusCode(404);

        given().auth().oauth2(token).queryParam("partnerId", partner)
                .queryParam("from", java.time.LocalDate.now().toString()).queryParam("to", java.time.LocalDate.now().toString())
                .when().get("/api/company/commission-movements").then().statusCode(200)
                .body("movements.size()", is(2)).body("sums.pp", is(10.0f)).body("sums.qp", is(5.0f))
                .body("sums.amount", is(0.0f));
        given().auth().oauth2(token).queryParam("partnerId", partner).queryParam("from", "2000-01-01")
                .queryParam("to", "2000-01-31")
                .when().get("/api/company/commission-movements").then().body("movements.size()", is(0));
        // Company one never sees them.
        given().auth().oauth2(demo()).when().get("/api/company/commission-movements").then()
                .body("movements.partnerId", not(hasItem(partner)));
        // Append-only: no update or delete.
        given().auth().oauth2(token).contentType("application/json").body("{}")
                .when().put("/api/company/commission-movements/" + sale).then().statusCode(anyOf(is(404), is(405)));
        given().auth().oauth2(token).when().delete("/api/company/commission-movements/" + sale)
                .then().statusCode(anyOf(is(404), is(405)));
        given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo"))
                .when().get("/api/company/commission-movements").then().statusCode(403);
    }

    @Test
    void bonusPoolBalanceHistoryAndScope() {
        String token = zwei();
        float balance = given().auth().oauth2(token).when().get("/api/company/bonus-pool")
                .then().statusCode(200).extract().path("balance");
        String reason = "Bonus ohne berechtigte Person " + UUID.randomUUID().toString().substring(0, 6);
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"kind\":\"POOL_IN\",\"amount\":30,\"reason\":\"" + reason + "\"}")
                .when().post("/api/company/bonus-pool").then().statusCode(200).body("amount", is(30.0f));
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"kind\":\"POOL_USE\",\"amount\":" + (balance + 35) + ",\"reason\":\"Zu viel\"}")
                .when().post("/api/company/bonus-pool").then().statusCode(409)
                .body("message", is("Der Pool reicht dafür nicht aus."));
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"kind\":\"POOL_USE\",\"amount\":10,\"reason\":\"Aktion Frühjahr\"}")
                .when().post("/api/company/bonus-pool").then().statusCode(200).body("amount", is(-10.0f));
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"kind\":\"CORRECTION\",\"amount\":-5,\"reason\":\"Tippfehler\"}")
                .when().post("/api/company/bonus-pool").then().statusCode(200);
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"kind\":\"POOL_IN\",\"amount\":0,\"reason\":\"Null\"}")
                .when().post("/api/company/bonus-pool").then().statusCode(400);
        given().auth().oauth2(token).when().get("/api/company/bonus-pool").then().statusCode(200)
                .body("balance", is(balance + 15)).body("movements.reason", hasItem(reason))
                .body("movements.partnerId", everyItem(nullValue()));
        given().auth().oauth2(token).queryParam("kind", "POOL_IN").when().get("/api/company/bonus-pool").then()
                .body("movements.kind", everyItem(is("POOL_IN"))).body("uses", is(0.0f));
        // Company one, partner role and the commission export see nothing of it.
        given().auth().oauth2(demo()).when().get("/api/company/bonus-pool").then()
                .body("movements.reason", not(hasItem(reason)));
        given().auth().oauth2(tokens.tokenFor("partner-zwei", "partner-zwei"))
                .when().get("/api/company/bonus-pool").then().statusCode(403);
        String csv = given().auth().oauth2(token).when().get("/api/company/commissions/export")
                .then().statusCode(200).extract().asString();
        org.junit.jupiter.api.Assertions.assertFalse(csv.contains(reason));
    }

    @Test
    void partnerSeesOwnCareerMovementsAndArticlePoints() {
        String partner = tokens.tokenFor("partner-demo", "partner-demo");
        given().auth().oauth2(partner).when().get("/api/partner/career").then().statusCode(200)
                .body("levelName", is("Stufe 1")).body("rank", is(1));
        given().auth().oauth2(partner).when().get("/api/partner/commission-movements").then().statusCode(200)
                .body("movements.createdBy", everyItem(nullValue()))
                .body("movements.partnerId", everyItem(nullValue()));
        // Movements of a company-two partner never show up for partner-demo.
        int other = partner();
        String reason = "Nur Zwei " + UUID.randomUUID().toString().substring(0, 6);
        correct(zwei(), other, "0", "0", "1", reason, null).statusCode(200);
        given().auth().oauth2(partner).when().get("/api/partner/commission-movements").then()
                .body("movements.reason", not(hasItem(reason)));
        given().auth().oauth2(partner).when().get("/api/partner/products").then().statusCode(200)
                .body("[0]", org.hamcrest.Matchers.hasKey("pp")).body("[0]", org.hamcrest.Matchers.hasKey("qp"))
                .body("[0]", org.hamcrest.Matchers.hasKey("expectedRatePercent"))
                .body("[0]", not(org.hamcrest.Matchers.hasKey("productGroup")))
                .body("[0]", not(org.hamcrest.Matchers.hasKey("commissionModelId")));
        given().auth().oauth2(partner).when().get("/api/partner/career").then().statusCode(200)
                .body("$", not(org.hamcrest.Matchers.hasKey("partners")));
    }
}
