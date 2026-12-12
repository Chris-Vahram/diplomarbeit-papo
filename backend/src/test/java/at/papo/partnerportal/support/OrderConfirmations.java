package at.papo.partnerportal.support;

import io.restassured.path.json.JsonPath;

import java.util.HashMap;
import java.util.Map;

import static io.restassured.RestAssured.given;

// The legal confirmation every portal order needs (order-confirmation-with-legal-consent D1):
// three ticks plus the AGB and Widerrufsbelehrung versions the given login currently sees.
public final class OrderConfirmations {

    private OrderConfirmations() {
    }

    public static String json(String token) {
        JsonPath texts = given().auth().oauth2(token)
                .when().get("/api/order-confirmation-texts")
                .then().statusCode(200).extract().jsonPath();
        return json(true, true, true, texts.getString("terms.version"), texts.getString("withdrawal.version"));
    }

    public static String json(boolean foreignAddress, boolean withdrawal, boolean terms,
                              String termsVersion, String withdrawalVersion) {
        return "{\"foreignAddress\":" + foreignAddress + ",\"withdrawal\":" + withdrawal + ",\"terms\":" + terms
                + ",\"termsVersion\":\"" + termsVersion + "\",\"withdrawalVersion\":\"" + withdrawalVersion + "\"}";
    }

    public static Map<String, Object> confirm(String token, Map<String, ?> body) {
        JsonPath texts = given().auth().oauth2(token)
                .when().get("/api/order-confirmation-texts")
                .then().statusCode(200).extract().jsonPath();
        Map<String, Object> result = new HashMap<>(body);
        result.put("confirmation", Map.of("foreignAddress", true, "withdrawal", true, "terms", true,
                "termsVersion", texts.getString("terms.version"),
                "withdrawalVersion", texts.getString("withdrawal.version")));
        return result;
    }

    // Adds a complete confirmation to an order request body (a JSON object).
    public static String confirm(String token, String body) {
        int end = body.lastIndexOf('}');
        return body.substring(0, end) + ",\"confirmation\":" + json(token) + "}";
    }
}
