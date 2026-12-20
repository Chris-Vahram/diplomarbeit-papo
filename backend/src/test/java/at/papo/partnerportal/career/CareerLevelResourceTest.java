package at.papo.partnerportal.career;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.TestCompanies;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;

// career-levels spec: levels, rates, partner level, manual change, migration. Level CRUD runs in
// company two with ranks of its own and removes what it creates, so other tests keep one level.
@QuarkusTest
class CareerLevelResourceTest {

    private static final String ADDRESS = "{\"street\":\"Teststraße 1\",\"postalCode\":\"4020\",\"city\":\"Linz\","
            + "\"country\":\"Österreich\"}";
    private static final String TAX = "{\"country\":\"AT\",\"type\":\"VAT_ID\",\"value\":\"ATU12345678\"}";

    @Inject
    KeycloakTestTokens tokens;

    @Inject
    CareerLevelMigrationService migration;

    private String zwei() {
        return tokens.tokenFor("company-zwei", "company-zwei");
    }

    private String demo() {
        return tokens.tokenFor("company-demo", "company-demo");
    }

    private static ValidatableResponse createLevel(String token, int rank, String name, String threshold) {
        return given().auth().oauth2(token).contentType("application/json")
                .body("{\"rank\":" + rank + ",\"name\":\"" + name + "\",\"qpThreshold\":" + threshold + "}")
                .when().post("/api/company/career-levels").then();
    }

    private static void delete(String token, int id) {
        given().auth().oauth2(token).when().delete("/api/company/career-levels/" + id).then().statusCode(204);
    }

    private static int lowestId(String token) {
        return given().auth().oauth2(token).when().get("/api/company/career-levels")
                .then().statusCode(200).extract().path("[0].id");
    }

    @Test
    void levelsAreValidatedAndListedInRankOrder() {
        String token = zwei();
        int two = createLevel(token, 2, "Testrang Zwei", "1000").statusCode(200).body("rank", is(2)).extract().path("id");
        try {
            createLevel(token, 3, "Testrang Drei", "1000").statusCode(400)
                    .body("message", is("Die QP-Grenze muss höher sein als bei der Stufe darunter."));
            createLevel(token, 2, "Anderer Name", "5000").statusCode(409);
            createLevel(token, 3, "testrang zwei", "5000").statusCode(409);
            given().auth().oauth2(token).when().get("/api/company/career-levels").then().statusCode(200)
                    .body("[0].rank", is(1)).body("[0].qpThreshold", is(0.0f))
                    .body("[1].name", is("Testrang Zwei"));
            int lowest = lowestId(token);
            given().auth().oauth2(token).contentType("application/json")
                    .body("{\"name\":\"Stufe 1\",\"qpThreshold\":10}")
                    .when().put("/api/company/career-levels/" + lowest).then().statusCode(400)
                    .body("message", is("Die niedrigste Stufe beginnt immer bei 0 QP."));
            given().auth().oauth2(token).when().delete("/api/company/career-levels/" + lowest).then().statusCode(409);
            // Foreign level and partner role.
            given().auth().oauth2(demo()).contentType("application/json")
                    .body("{\"name\":\"Gekapert\",\"qpThreshold\":2000}")
                    .when().put("/api/company/career-levels/" + two).then().statusCode(404);
            given().auth().oauth2(demo()).when().delete("/api/company/career-levels/" + two).then().statusCode(404);
            given().auth().oauth2(demo()).when().get("/api/company/career-levels")
                    .then().body("id", not(hasItem(two)));
            given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo"))
                    .when().get("/api/company/career-levels").then().statusCode(403);
        } finally {
            delete(token, two);
        }
    }

    @Test
    void ratesAreStoredPerLevelAndModel() {
        String token = zwei();
        int model = given().auth().oauth2(token).contentType("application/json")
                .body("{\"code\":\"CLT-RATE\",\"name\":\"Satztest\"}")
                .when().post("/api/company/commission-models").then().statusCode(200).extract().path("id");
        int lowest = lowestId(token);
        String path = "/api/company/career-levels/" + lowest + "/rates/" + model;
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"salesPercent\":20,\"trainingBonusPercent\":10}")
                .when().put(path).then().statusCode(200)
                .body("salesPercent", is(20.0f)).body("trainingBonusPercent", is(10.0f));
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"salesPercent\":101,\"trainingBonusPercent\":0}")
                .when().put(path).then().statusCode(400)
                .body("message", is("Der Satz muss zwischen 0 und 100 % liegen."));
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"salesPercent\":-1,\"trainingBonusPercent\":0}")
                .when().put(path).then().statusCode(400);
        given().auth().oauth2(token).when().get("/api/company/career-levels/rates").then().statusCode(200)
                .body("findAll { it.commissionModelId == " + model + " }.salesPercent", hasItem(20.0f));
        // A foreign model is not found.
        given().auth().oauth2(demo()).contentType("application/json")
                .body("{\"salesPercent\":5,\"trainingBonusPercent\":0}")
                .when().put("/api/company/career-levels/" + lowestId(demo()) + "/rates/" + model)
                .then().statusCode(404);
    }

    @Test
    void newPartnerStartsAtLowestLevelAndChangesManuallyWithReason() {
        String token = zwei();
        int partner = given().auth().oauth2(token).contentType("application/json")
                .body("{\"partnerNumber\":\"CLT-" + System.nanoTime() + "\",\"firstName\":\"Stufen\",\"lastName\":\"Test\","
                        + "\"address\":" + ADDRESS + ",\"taxIdentifier\":" + TAX + "}")
                .when().post("/api/company/partners").then().statusCode(200)
                .body("careerLevelName", is("Stufe 1")).body("$", not(org.hamcrest.Matchers.hasKey("commissionPercent")))
                .extract().path("id");
        int high = createLevel(token, 40, "Testrang Vierzig", "900000").statusCode(200).extract().path("id");
        String path = "/api/company/partners/" + partner + "/career-level";
        try {
            given().auth().oauth2(token).contentType("application/json")
                    .body("{\"levelId\":" + high + ",\"reason\":\"\"}")
                    .when().put(path).then().statusCode(400).body("message", is("Bitte einen Grund angeben."));
            given().auth().oauth2(token).contentType("application/json")
                    .body("{\"levelId\":" + high + ",\"reason\":\"Sonderregel laut Vertrag\"}")
                    .when().put(path).then().statusCode(200)
                    .body("fromLevelName", is("Stufe 1")).body("toLevelName", is("Testrang Vierzig"))
                    .body("cause", is("MANUAL")).body("changedBy", is("company-zwei"));
            given().auth().oauth2(token).when().get("/api/company/partners/" + partner).then()
                    .body("careerLevelName", is("Testrang Vierzig"));
            given().auth().oauth2(token).when().delete("/api/company/career-levels/" + high).then().statusCode(409);
            given().auth().oauth2(token).when().get(path + "/history").then().statusCode(200)
                    .body("[0].reason", is("Sonderregel laut Vertrag"));
            // Foreign partner.
            given().auth().oauth2(demo()).when().get(path + "/history").then().statusCode(404);
            given().auth().oauth2(demo()).contentType("application/json")
                    .body("{\"levelId\":" + high + ",\"reason\":\"Fremdzugriff\"}")
                    .when().put(path).then().statusCode(404);
            given().auth().oauth2(token).contentType("application/json")
                    .body("{\"levelId\":" + lowestId(token) + ",\"reason\":\"Zurück auf Anfang\"}")
                    .when().put(path).then().statusCode(200);
        } finally {
            delete(token, high);
        }
    }

    @Test
    void migrationAssignsLowestLevelOnceAndIsIdempotent() {
        CompanyProfile company = TestCompanies.one();
        Long partnerId = QuarkusTransaction.requiringNew().call(() -> {
            Partner partner = new Partner();
            partner.company = CompanyProfile.findById(company.id);
            partner.partnerNumber = "CLT-MIG-" + System.nanoTime();
            partner.firstName = "Ohne";
            partner.lastName = "Stufe";
            partner.address = new at.papo.partnerportal.common.Address("Teststraße 3", "4020", "Linz", "Österreich");
            partner.taxIdentifier = new at.papo.partnerportal.business.BusinessTaxIdentifier("AT",
                    at.papo.partnerportal.business.BusinessTaxIdentifierType.VAT_ID, "ATU00000000");
            partner.persist();
            return partner.id;
        });
        migration.migrate();
        long levels = QuarkusTransaction.requiringNew().call(() -> CareerLevel.count("company.id", company.id));
        long changes = QuarkusTransaction.requiringNew().call(() -> PartnerLevelChange.count("partner.id", partnerId));
        assertEquals(1, changes);
        QuarkusTransaction.requiringNew().run(() -> {
            Partner partner = Partner.findById(partnerId);
            assertEquals(1, partner.careerLevel.rank);
            PartnerLevelChange change = PartnerLevelChange.find("partner.id", partnerId).firstResult();
            assertEquals(PartnerLevelChange.Cause.MIGRATION, change.cause);
        });
        migration.migrate();
        assertEquals(levels, QuarkusTransaction.requiringNew().call(() -> CareerLevel.count("company.id", company.id)));
        assertEquals(1, QuarkusTransaction.requiringNew().call(() -> PartnerLevelChange.count("partner.id", partnerId)));
        assertEquals(0, QuarkusTransaction.requiringNew().call(() -> CareerLevelRate.count("level.company.id = ?1 "
                + "and level.name = 'Stufe 1' and commissionModel.code = 'NIEMALS'", company.id)));
    }
}
