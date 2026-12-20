package at.papo.partnerportal.shop;

import at.papo.partnerportal.partner.Partner;
import io.quarkus.narayana.jta.QuarkusTransaction;

import static io.restassured.RestAssured.given;

// Shops exist only after the company's enablement (add-shop-enablement); tests enable explicitly.
final class TestShops {

    private TestShops() {
    }

    // Inside a running transaction: the partner's enabled shop, enabling it first if needed.
    static PartnerShop enabled(PartnerShopService service, Partner partner) {
        if (!service.isEnabled(partner)) {
            service.enableInTransaction(partner.id, null, "test");
        }
        return service.requireEnabled(partner);
    }

    // Through the company API, as the "Webshop" dialog does.
    static void enable(String companyToken, long partnerId) {
        given().auth().oauth2(companyToken).contentType("application/json").body("{}")
                .when().post("/api/company/partners/" + partnerId + "/shop/enable")
                .then().statusCode(200);
    }

    // Shared demo partners stay enabled across tests: enable only if not yet done.
    static void ensureEnabled(String companyToken, long partnerId) {
        String status = given().auth().oauth2(companyToken)
                .when().get("/api/company/partners/" + partnerId + "/shop")
                .then().statusCode(200).extract().path("status");
        if ("NOT_ENABLED".equals(status)) {
            enable(companyToken, partnerId);
        }
    }

    static void ensureDemoEnabled(String companyToken) {
        ensureEnabled(companyToken, partnerId("PARTNER-DEMO"));
    }

    // partner-zwei (Z-0001) of the second test company, enabled by company-zwei.
    static void ensureZweiEnabled(String companyZweiToken) {
        ensureEnabled(companyZweiToken, partnerId("Z-0001"));
    }

    static long partnerId(String partnerNumber) {
        return QuarkusTransaction.requiringNew().call(
                () -> Partner.<Partner>find("partnerNumber", partnerNumber).firstResult().id);
    }
}
