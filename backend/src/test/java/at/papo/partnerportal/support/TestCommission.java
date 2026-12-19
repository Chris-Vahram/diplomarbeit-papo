package at.papo.partnerportal.support;

import static io.restassured.RestAssured.given;

// Commission models and rates for order tests (add-career-levels-and-commission-ledger): creates the
// model in the caller's company and sets the sales rate on its lowest level, the level every test
// partner holds unless a test changes it.
public final class TestCommission {

    private TestCommission() {
    }

    public static int model(String companyToken, String code, String salesPercent) {
        int model = given().auth().oauth2(companyToken).contentType("application/json")
                .body("{\"code\":\"" + code + "\",\"name\":\"Testmodell " + code + "\"}")
                .when().post("/api/company/commission-models").then().statusCode(200).extract().path("id");
        rate(companyToken, model, salesPercent);
        return model;
    }

    public static void rate(String companyToken, int model, String salesPercent) {
        int lowest = given().auth().oauth2(companyToken).when().get("/api/company/career-levels")
                .then().statusCode(200).extract().path("[0].id");
        given().auth().oauth2(companyToken).contentType("application/json")
                .body("{\"salesPercent\":" + salesPercent + ",\"trainingBonusPercent\":0}")
                .when().put("/api/company/career-levels/" + lowest + "/rates/" + model).then().statusCode(200);
    }
}
