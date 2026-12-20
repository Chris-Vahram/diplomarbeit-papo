package at.papo.partnerportal.shop;

import at.papo.partnerportal.partner.Partner;
import io.quarkus.arc.Arc;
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

    // Released and online as far as the company decides (add-shop-change-review): submission of the
    // current draft and its approval, as in production. A shop already released and not taken
    // offline stays as it is; an open submission is approved as it stands.
    static void release(long partnerId) {
        QuarkusTransaction.requiringNew().run(() -> {
            PartnerShop shop = PartnerShop.<PartnerShop>find("partner.id", partnerId).firstResult();
            if (!ShopReviewService.needsFullReview(shop) || ShopReviewCycle.openFor(shop).isPresent()) {
                return;
            }
            reviews().publish(shop.partner, shop.draftRevision, "test-partner");
        });
        approveOpen(partnerId);
    }

    // Submits the current draft as the partner would ("Zur Prüfung einreichen").
    static void submit(long partnerId) {
        QuarkusTransaction.requiringNew().run(() -> {
            PartnerShop shop = PartnerShop.<PartnerShop>find("partner.id", partnerId).firstResult();
            reviews().publish(shop.partner, shop.draftRevision, "test-partner");
        });
    }

    // Open review of the partner's shop: {id, snapshotId}.
    static long[] openReview(long partnerId) {
        return QuarkusTransaction.requiringNew().call(() -> {
            PartnerShop shop = PartnerShop.<PartnerShop>find("partner.id", partnerId).firstResult();
            ShopReviewCycle cycle = ShopReviewCycle.openFor(shop).orElseThrow();
            return new long[] { cycle.id, ShopSnapshot.of(shop, ShopSnapshot.Kind.SUBMITTED).orElseThrow().id };
        });
    }

    // Approves the open submission of the partner's shop, if any.
    static void approveOpen(long partnerId) {
        QuarkusTransaction.requiringNew().run(() -> {
            PartnerShop shop = PartnerShop.<PartnerShop>find("partner.id", partnerId).firstResult();
            ShopReviewCycle.openFor(shop).ifPresent(cycle -> reviews().approve(shop.partner.company, cycle.id,
                    ShopSnapshot.of(shop, ShopSnapshot.Kind.SUBMITTED).orElseThrow().id, "test-company"));
        });
    }

    private static ShopReviewService reviews() {
        return Arc.container().instance(ShopReviewService.class).get();
    }
}
