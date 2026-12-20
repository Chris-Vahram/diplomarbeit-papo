package at.papo.partnerportal.shop;

import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.support.KeycloakTestTokens;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;

// shop-public-access spec "Public shop kill switch": the deployment default (switch off).
@QuarkusTest
@TestProfile(PublicShopSwitchOffTest.SwitchOff.class)
class PublicShopSwitchOffTest {

    public static class SwitchOff implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("papo.shop.public-enabled", "false");
        }
    }

    @Inject
    KeycloakTestTokens tokens;

    @Test
    void releasedOnlineShopStaysUnreachableWhileManagementWorks() {
        String companyToken = tokens.tokenFor("company-demo", "company-demo");
        long partnerId = Partner.<Partner>find("partnerNumber", "PARTNER-DEMO").firstResult().id;
        String shopPath = "/api/company/partners/" + partnerId + "/shop";
        TestShops.ensureEnabled(companyToken, partnerId);

        TestShops.release(partnerId);
        String kennung = given().auth().oauth2(companyToken)
                .when().get(shopPath)
                .then().statusCode(200)
                .body("status", is("ONLINE"))
                .body("publicEnabled", is(false))
                .extract().path("kennung");

        given().when().get("/api/shop/" + kennung)
                .then().statusCode(404)
                .header("X-Robots-Tag", "noindex")
                .body("message", is("Dieser Shop ist derzeit nicht erreichbar."));

        given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo"))
                .when().get("/api/partner/shop")
                .then().statusCode(200)
                .body("status", is("ONLINE"))
                .body("publicEnabled", is(false));
    }

    // customer-double-opt-in spec "Public confirmation page": independent of the shop kill switch.
    @Test
    void doiConfirmationWorksWithoutLoginWhileShopsAreOff() {
        long id = at.papo.partnerportal.doi.DoiTestSupport.createId(tokens.tokenFor("partner-demo", "partner-demo"),
                "Ohne Shop", "ohne-shop@example.at");
        String link = at.papo.partnerportal.doi.DoiTestSupport.pendingLink(id);
        given().contentType("application/json").body(Map.of("token", link))
                .when().post("/api/public/doi/confirm")
                .then().statusCode(200);
        org.junit.jupiter.api.Assertions.assertEquals(at.papo.partnerportal.customer.DoiStatus.BESTAETIGT,
                at.papo.partnerportal.doi.DoiTestSupport.kunde(id).doiStatus);
    }

    // legal-text-versions spec: the public legal-text page does not depend on the shop kill switch.
    @Test
    void legalTextPageWorksWhileShopsAreOff() {
        given().when().get("/api/public/legal-texts/agb/" + at.papo.partnerportal.doi.LegalVersions.PLACEHOLDER)
                .then().statusCode(200)
                .body("placeholder", is(true));
    }
}
