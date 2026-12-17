package at.papo.partnerportal.product;

import at.papo.partnerportal.support.KeycloakTestTokens;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.Response;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;

// extend-article-master: article number, DE zone, PP/QP, product group, Fachbereich assignment.
@QuarkusTest
class ArticleMasterResourceTest {

    @Inject
    KeycloakTestTokens tokens;

    private String demo() {
        return tokens.tokenFor("company-demo", "company-demo");
    }

    private static String article(String number, String extra) {
        return "{\"articleNumber\":\"" + number + "\",\"name\":\"Stamm " + number + "\",\"netPrice\":10,"
                + "\"productGroup\":\"A\",\"available\":true" + extra + "}";
    }

    private io.restassured.response.ValidatableResponse create(String token, String body) {
        return given().auth().oauth2(token).contentType("application/json").body(body)
                .when().post("/api/company/products").then();
    }

    @Test
    void numberKeepsZerosAndIsUniquePerCompanyCaseInsensitive() {
        create(demo(), article(" 0004711 ", "")).statusCode(200).body("articleNumber", is("0004711"));
        create(demo(), article("0004711", "")).statusCode(409)
                .body("message", is("Diese Artikelnummer ist bereits vergeben."));
        create(demo(), article("STM-ab-10", "")).statusCode(200);
        create(demo(), article("stm-AB-10", "")).statusCode(409);
        create(tokens.tokenFor("company-zwei", "company-zwei"), article("0004711", "")).statusCode(200);
    }

    @Test
    void invalidAndReservedNumbersAreRejected() {
        create(demo(), article("12 34", "")).statusCode(400).body("message",
                is("Artikelnummer: nur Buchstaben, Ziffern, Bindestrich, Punkt und Schrägstrich, höchstens 30 Zeichen."));
        create(demo(), article("papo-7", "")).statusCode(400)
                .body("message", is("Das Präfix PAPO- ist für vorläufige Nummern reserviert."));
        create(demo(), "{\"name\":\"Ohne Nummer\",\"netPrice\":1,\"productGroup\":\"A\"}").statusCode(400);
    }

    @Test
    void germanZonePointsAndGroupAreValidated() {
        create(demo(), article("STM-DE1", ",\"netPriceDe\":9.5,\"taxRateDe\":19,\"pp\":12.5,\"qp\":10"))
                .statusCode(200)
                .body("netPriceDe", is(9.5f)).body("taxRateDe", is(19.0f))
                .body("pp", is(12.5f)).body("qp", is(10.0f)).body("productGroup", is("A"));
        create(demo(), article("STM-DE2", ",\"netPriceDe\":9.5")).statusCode(400)
                .body("message", is("Für Deutschland bitte Nettopreis und Steuersatz angeben."));
        create(demo(), article("STM-DE3", ",\"netPriceDe\":9.5,\"taxRateDe\":20")).statusCode(400)
                .body("message", is("Bitte einen gültigen Steuersatz wählen."));
        create(demo(), article("STM-PP", ",\"pp\":-1")).statusCode(400)
                .body("message", is("PP und QP dürfen nicht negativ sein."));
        create(demo(), "{\"articleNumber\":\"STM-F\",\"name\":\"Gruppe F\",\"netPrice\":1,\"productGroup\":\"F\"}")
                .statusCode(400).body("message", is("Bitte eine Produktgruppe von A bis E wählen."));
    }

    @Test
    void partnerSeesNumberButNoPointsOrGroup() {
        given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo"))
                .when().get("/api/partner/products")
                .then().statusCode(200)
                .body("[0]", hasKey("articleNumber"))
                .body("[0]", not(hasKey("pp")))
                .body("[0]", not(hasKey("qp")))
                .body("[0]", not(hasKey("productGroup")));
    }

    @Test
    void parallelCreatesWithTheSameNumberStoreItOnce() throws Exception {
        String token = demo();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Future<Response>> calls = List.of(1, 2).stream().map(i -> executor.submit(() -> {
                start.await();
                return given().auth().oauth2(token).contentType("application/json").body(article("STM-PAR", ""))
                        .when().post("/api/company/products").then().extract().response();
            })).toList();
            start.countDown();
            List<Integer> codes = new java.util.ArrayList<>();
            for (Future<Response> call : calls) {
                codes.add(call.get(20, TimeUnit.SECONDS).statusCode());
            }
            codes.sort(Integer::compare);
            assertEquals(List.of(200, 409), codes);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void fachbereichCatalogAndAssignment() {
        String token = demo();
        int area = given().auth().oauth2(token).contentType("application/json")
                .body("{\"code\":\"stm\",\"name\":\"Stammtest\"}")
                .when().post("/api/company/specialist-areas")
                .then().statusCode(200).body("code", is("STM")).extract().path("id");
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"code\":\"STM\",\"name\":\"Anderer Name\"}")
                .when().post("/api/company/specialist-areas")
                .then().statusCode(409).body("message", is("Dieses Kürzel ist bereits vergeben."));
        String zwei = tokens.tokenFor("company-zwei", "company-zwei");
        int foreignArea = given().auth().oauth2(zwei).contentType("application/json")
                .body("{\"code\":\"STM\",\"name\":\"Stammtest\"}")
                .when().post("/api/company/specialist-areas")
                .then().statusCode(200).extract().path("id");
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"code\":\"STM\",\"name\":\"Übernahme\",\"active\":false}")
                .when().put("/api/company/specialist-areas/" + foreignArea).then().statusCode(404);
        given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo"))
                .when().get("/api/company/specialist-areas").then().statusCode(403);

        int product = create(token, article("STM-FB1", ",\"specialistAreaId\":" + area)).statusCode(200)
                .body("specialistAreaCode", is("STM")).extract().path("id");
        create(token, article("STM-FB2", ",\"specialistAreaId\":" + foreignArea)).statusCode(400)
                .body("message", is("Fachbereich nicht gefunden."));

        given().auth().oauth2(token).contentType("application/json")
                .body("{\"code\":\"STM\",\"name\":\"Stammtest\",\"active\":false}")
                .when().put("/api/company/specialist-areas/" + area).then().statusCode(200).body("active", is(false));
        // Existing assignment survives deactivation and an unrelated edit; a new one is rejected.
        given().auth().oauth2(token).contentType("application/json")
                .body(article("STM-FB1", ",\"specialistAreaId\":" + area))
                .when().put("/api/company/products/" + product).then().statusCode(200)
                .body("specialistAreaCode", is("STM"));
        create(token, article("STM-FB3", ",\"specialistAreaId\":" + area)).statusCode(400)
                .body("message", is("Fachbereich ist deaktiviert."));
    }

    @Test
    void trainingFlagsAreIndependentAndExplicitOpenClearsThem() {
        String token = demo();
        int area = given().auth().oauth2(token).contentType("application/json")
                .body("{\"code\":\"FLAGS\",\"name\":\"Einstufung\"}")
                .when().post("/api/company/specialist-areas").then().statusCode(200).extract().path("id");
        String assignment = ",\"specialistAreaId\":" + area;
        int id = create(token, article("STM-FLAGS", assignment)).statusCode(200)
                .body("qualifiesOwnership", org.hamcrest.Matchers.nullValue())
                .body("requiresInstruction", org.hamcrest.Matchers.nullValue()).extract().path("id");
        String path = "/api/company/products/" + id;

        for (String ownership : List.of("JA", "NEIN")) {
            for (String instruction : List.of("JA", "NEIN")) {
                given().auth().oauth2(token).contentType("application/json")
                        .body(article("STM-FLAGS", assignment + trainingFlags(ownership, instruction)))
                        .when().put(path).then().statusCode(200);
                given().auth().oauth2(token).when().get(path).then().statusCode(200)
                        .body("qualifiesOwnership", is(ownership.equals("JA")))
                        .body("requiresInstruction", is(instruction.equals("JA")));
            }
        }
        given().auth().oauth2(token).contentType("application/json")
                .body(article("STM-FLAGS", assignment + trainingFlags("JA", "NEIN")))
                .when().put(path).then().statusCode(200);
        given().auth().oauth2(token).contentType("application/json").body(article("STM-FLAGS", assignment))
                .when().put(path).then().statusCode(200)
                .body("qualifiesOwnership", is(true)).body("requiresInstruction", is(false));
        given().auth().oauth2(token).contentType("application/json").body(article("STM-FLAGS", ""))
                .when().put(path).then().statusCode(400)
                .body("message", is("Qualifizierende Ware braucht einen Fachbereich."));
        for (String caller : List.of("company-zwei", "partner-demo")) {
            given().auth().oauth2(tokens.tokenFor(caller, caller)).contentType("application/json")
                    .body(article("STM-FLAGS", trainingFlags("OFFEN", "OFFEN")))
                    .when().put(path).then().statusCode(caller.equals("company-zwei") ? 404 : 403);
        }
        given().auth().oauth2(token).when().get(path).then().statusCode(200)
                .body("qualifiesOwnership", is(true)).body("requiresInstruction", is(false))
                .body("specialistAreaId", is(area));
        given().auth().oauth2(token).contentType("application/json")
                .body(article("STM-FLAGS", trainingFlags("OFFEN", "OFFEN")))
                .when().put(path).then().statusCode(200)
                .body("qualifiesOwnership", org.hamcrest.Matchers.nullValue())
                .body("requiresInstruction", org.hamcrest.Matchers.nullValue());
    }

    @Test
    void rejectsUnsupportedTrainingClassifications() {
        create(demo(), article("STM-NOAREA-FLAG", trainingFlags("JA", "NEIN"))).statusCode(400)
                .body("message", is("Qualifizierende Ware braucht einen Fachbereich."));
        create(demo(), article("STM-INVALID-FLAG", trainingFlags("1", "OFFEN"))).statusCode(400);
    }

    private static String trainingFlags(String ownership, String instruction) {
        return ",\"qualifiesOwnership\":\"" + ownership + "\",\"requiresInstruction\":\"" + instruction + "\"";
    }

    @Test
    void migratedArticleKeepsItsPlaceholderWhenEdited() {
        long id = io.quarkus.narayana.jta.QuarkusTransaction.requiringNew().call(() -> {
            Product product = new Product();
            product.company = at.papo.partnerportal.support.TestCompanies.one();
            product.name = "Migriert";
            product.setNetPriceAt(new java.math.BigDecimal("10"), new java.math.BigDecimal("20"));
            product.productGroup = ProductGroup.E;
            product.persist();
            product.setArticleNumber(ArticleNumbers.placeholder(product.id));
            return product.id;
        });
        String placeholder = "PAPO-" + id;
        given().auth().oauth2(demo()).contentType("application/json")
                .body("{\"articleNumber\":\"" + placeholder + "\",\"name\":\"Migriert\",\"netPrice\":10,"
                        + "\"productGroup\":\"E\",\"available\":false}")
                .when().put("/api/company/products/" + id).then().statusCode(200)
                .body("articleNumber", is(placeholder)).body("available", is(false));
        given().auth().oauth2(demo()).contentType("application/json")
                .body("{\"articleNumber\":\"PAPO-1" + id + "\",\"name\":\"Migriert\",\"netPrice\":10,\"productGroup\":\"E\"}")
                .when().put("/api/company/products/" + id).then().statusCode(400)
                .body("message", is("Das Präfix PAPO- ist für vorläufige Nummern reserviert."));
    }

    @Test
    void oversizedValuesAreRejectedWithAMessage() {
        create(demo(), "{\"articleNumber\":\"STM-BIG\",\"name\":\"Zu teuer\",\"netPrice\":90000000,\"productGroup\":\"A\"}")
                .statusCode(400).body("message", is("Wert ist zu groß (höchstens 99.999.999,99)."));
        create(demo(), article("STM-BIGPP", ",\"pp\":100000000")).statusCode(400)
                .body("message", is("Wert ist zu groß (höchstens 99.999.999,99)."));
    }
}
