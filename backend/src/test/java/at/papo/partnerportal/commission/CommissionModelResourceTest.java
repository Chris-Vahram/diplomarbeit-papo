package at.papo.partnerportal.commission;

import at.papo.partnerportal.support.KeycloakTestTokens;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;

// commission-models spec: company catalog, unique code, inactive model, tenant isolation.
@QuarkusTest
class CommissionModelResourceTest {

    @Inject
    KeycloakTestTokens tokens;

    private String demo() {
        return tokens.tokenFor("company-demo", "company-demo");
    }

    private String zwei() {
        return tokens.tokenFor("company-zwei", "company-zwei");
    }

    private static ValidatableResponse create(String token, String code, String name) {
        return given().auth().oauth2(token).contentType("application/json")
                .body("{\"code\":\"" + code + "\",\"name\":\"" + name + "\"}")
                .when().post("/api/company/commission-models").then();
    }

    @Test
    void createListAndDuplicateCode() {
        String token = demo();
        create(token, "cmt-vital", "Vitalstoffe Test").statusCode(200)
                .body("code", is("CMT-VITAL")).body("active", is(true));
        create(token, "CMT-VITAL", "Anders").statusCode(409)
                .body("message", is("Dieses Provisionsmodell gibt es schon."));
        create(token, "kein code!", "X").statusCode(400);
        given().auth().oauth2(token).when().get("/api/company/commission-models")
                .then().statusCode(200).body("code", hasItem("CMT-VITAL"));
        // Same code in another company is independent.
        create(zwei(), "CMT-VITAL", "Vital Zwei").statusCode(200);
    }

    @Test
    void foreignModelIsInvisibleAndUnchangeable() {
        int id = create(demo(), "CMT-FOREIGN", "Fremd").statusCode(200).extract().path("id");
        given().auth().oauth2(zwei()).contentType("application/json")
                .body("{\"code\":\"CMT-FOREIGN\",\"name\":\"Übernommen\"}")
                .when().put("/api/company/commission-models/" + id).then().statusCode(404);
        given().auth().oauth2(zwei()).when().get("/api/company/commission-models")
                .then().statusCode(200).body("id", not(hasItem(id)));
    }

    @Test
    void deactivateKeepsModel() {
        String token = demo();
        int id = create(token, "CMT-OFF", "Aus").statusCode(200).extract().path("id");
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"code\":\"CMT-OFF\",\"name\":\"Aus\",\"active\":false}")
                .when().put("/api/company/commission-models/" + id)
                .then().statusCode(200).body("active", is(false));
    }

    @Test
    void partnerRoleIsDenied() {
        given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo"))
                .when().get("/api/company/commission-models").then().statusCode(403);
    }
}
