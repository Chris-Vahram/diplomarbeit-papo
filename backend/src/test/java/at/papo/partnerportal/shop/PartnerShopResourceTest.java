package at.papo.partnerportal.shop;

import at.papo.partnerportal.support.TestCompanies;
import at.papo.partnerportal.business.BusinessTaxIdentifier;
import at.papo.partnerportal.business.BusinessTaxIdentifierType;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.enablement.ProductEnablement;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.support.KeycloakTestTokens;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
class PartnerShopResourceTest {

    private static final String AVAILABLE_PRODUCT = "Kabeltrommel 25m";
    private static final String UNAVAILABLE_PRODUCT = "Wasserwaage 100cm";

    @Inject
    KeycloakTestTokens tokens;

    private String companyToken() {
        return tokens.tokenFor("company-demo", "company-demo");
    }

    private long createPartner(String name, String... enabledProducts) {
        return QuarkusTransaction.requiringNew().call(() -> {
            Partner partner = new Partner();
            partner.company = TestCompanies.one();
            partner.partnerNumber = "SHOP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            partner.companyName = name;
            partner.commissionPercent = new BigDecimal("10.00");
            partner.address = new Address("Teststraße 1", "4020", "Linz", "Österreich");
            partner.taxIdentifier = new BusinessTaxIdentifier("AT", BusinessTaxIdentifierType.VAT_ID, "ATU12345675");
            partner.persist();
            for (String productName : enabledProducts) {
                ProductEnablement enablement = new ProductEnablement();
                enablement.partner = partner;
                enablement.product = Product.find("name", productName).firstResult();
                enablement.persist();
            }
            return partner.id;
        });
    }

    private void setActive(long partnerId, boolean active) {
        QuarkusTransaction.requiringNew().run(() -> Partner.<Partner>findById(partnerId).active = active);
    }

    private String shopPath(long partnerId) {
        return "/api/company/partners/" + partnerId + "/shop";
    }

    private void enable(long partnerId) {
        TestShops.enable(companyToken(), partnerId);
    }

    private void release(long partnerId) {
        enable(partnerId);
        TestShops.release(partnerId);
    }

    @Test
    void companyReleasesShopAndPublicSeesMinimalData() {
        long partnerId = createPartner("Huemer Elektro GmbH", AVAILABLE_PRODUCT);

        // Without enablement the dialog shows the suggestion; no record exists yet.
        given().auth().oauth2(companyToken())
                .when().get(shopPath(partnerId))
                .then().statusCode(200)
                .body("kennung", is("huemer-elektro-gmbh"))
                .body("status", is("NOT_ENABLED"));
        org.junit.jupiter.api.Assertions.assertEquals(0L, QuarkusTransaction.requiringNew().call(
                () -> PartnerShop.count("partner.id", partnerId)));

        given().auth().oauth2(companyToken())
                .contentType(ContentType.JSON).body(Map.of("kennung", "huemer-elektro-gmbh"))
                .when().post(shopPath(partnerId) + "/enable")
                .then().statusCode(200)
                .body("kennung", is("huemer-elektro-gmbh"))
                .body("publicPath", is("/shop/huemer-elektro-gmbh"))
                .body("status", is("NOT_RELEASED"))
                .body("enabledBy", is("company-demo"))
                .body("enabledAt", notNullValue())
                .body("publicEnabled", is(true));

        given().when().get("/api/shop/huemer-elektro-gmbh")
                .then().statusCode(404)
                .header("X-Robots-Tag", "noindex")
                .body("message", is("Dieser Shop ist derzeit nicht erreichbar."));

        TestShops.release(partnerId);

        given().when().get("/api/shop/huemer-elektro-gmbh")
                .then().statusCode(200)
                .header("X-Robots-Tag", "noindex")
                .body("kennung", is("huemer-elektro-gmbh"))
                .body("displayName", is("Huemer Elektro GmbH"))
                .body("reachable", is(true))
                .body("accountsEnabled", is(true))
                .body("size()", is(4));
    }

    @Test
    void collidingNameGetsNumericSuffix() {
        long first = createPartner("Kollision Shop KG");
        long second = createPartner("Kollision Shop KG");

        enable(first);
        given().auth().oauth2(companyToken()).when().get(shopPath(first))
                .then().statusCode(200).body("kennung", is("kollision-shop-kg"));
        // The suggestion for the second partner already avoids the taken identifier.
        given().auth().oauth2(companyToken()).when().get(shopPath(second))
                .then().statusCode(200).body("kennung", is("kollision-shop-kg-2"));
        enable(second);
        given().auth().oauth2(companyToken()).when().get(shopPath(second))
                .then().statusCode(200).body("kennung", is("kollision-shop-kg-2"));
        // A second enablement keeps the one record per partner.
        given().auth().oauth2(companyToken()).contentType(ContentType.JSON).body("{}")
                .when().post(shopPath(second) + "/enable")
                .then().statusCode(409).body("message", is("Der Webshop ist bereits freigeschaltet."));
    }

    @Test
    void concurrentEnablementsCreateOneShopWithoutError() throws Exception {
        long first = createPartner("Gleichzeitig Test KG");
        long second = createPartner("Gleichzeitig Test KG");
        String token = companyToken();
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(6);
        try {
            java.util.List<java.util.concurrent.Future<io.restassured.response.Response>> calls = new java.util.ArrayList<>();
            for (int i = 0; i < 6; i++) {
                long partnerId = i % 2 == 0 ? first : second;
                calls.add(pool.submit(() -> given().auth().oauth2(token).contentType(ContentType.JSON).body("{}")
                        .when().post(shopPath(partnerId) + "/enable")));
            }
            int succeeded = 0;
            for (var call : calls) {
                int status = call.get().statusCode();
                org.junit.jupiter.api.Assertions.assertTrue(status == 200 || status == 409, "status " + status);
                succeeded += status == 200 ? 1 : 0;
            }
            org.junit.jupiter.api.Assertions.assertEquals(2, succeeded);
        } finally {
            pool.shutdown();
        }

        String firstKennung = given().auth().oauth2(token).when().get(shopPath(first)).then().extract().path("kennung");
        String secondKennung = given().auth().oauth2(token).when().get(shopPath(second)).then().extract().path("kennung");
        org.junit.jupiter.api.Assertions.assertNotEquals(firstKennung, secondKennung);
        long shops = QuarkusTransaction.requiringNew().call(
                () -> PartnerShop.count("partner.id in ?1", java.util.List.of(first, second)));
        org.junit.jupiter.api.Assertions.assertEquals(2, shops);
    }

    @Test
    void takedownRequiresReasonAndReleaseClearsIt() {
        long partnerId = createPartner("Takedown Test OG", AVAILABLE_PRODUCT);

        given().auth().oauth2(companyToken())
                .contentType(ContentType.JSON).body(Map.of("reason", "Noch nicht freigegeben."))
                .when().post(shopPath(partnerId) + "/takedown")
                .then().statusCode(409);

        release(partnerId);

        given().auth().oauth2(companyToken())
                .contentType(ContentType.JSON).body(Map.of())
                .when().post(shopPath(partnerId) + "/takedown")
                .then().statusCode(400);
        given().auth().oauth2(companyToken())
                .contentType(ContentType.JSON).body(Map.of("reason", "  zu kurz  "))
                .when().post(shopPath(partnerId) + "/takedown")
                .then().statusCode(400);
        given().auth().oauth2(companyToken())
                .contentType(ContentType.JSON).body(Map.of("reason", "x".repeat(501)))
                .when().post(shopPath(partnerId) + "/takedown")
                .then().statusCode(400);

        given().auth().oauth2(companyToken())
                .contentType(ContentType.JSON).body(Map.of("reason", "Preise auf der Startseite veraltet."))
                .when().post(shopPath(partnerId) + "/takedown")
                .then().statusCode(200)
                .body("status", is("OFFLINE_COMPANY"))
                .body("offlineReason", is("Preise auf der Startseite veraltet."));

        given().when().get("/api/shop/takedown-test-og").then().statusCode(404);

        // Online again only by approving a full review of the partner's submission.
        TestShops.submit(partnerId);
        given().auth().oauth2(companyToken()).when().get(shopPath(partnerId))
                .then().statusCode(200)
                .body("status", is("IN_REVIEW"))
                .body("submission.fullReview", is(true));
        TestShops.approveOpen(partnerId);
        given().auth().oauth2(companyToken()).when().get(shopPath(partnerId))
                .then().statusCode(200)
                .body("status", is("ONLINE"))
                .body("offlineReason", nullValue());
    }

    @Test
    void inactivePartnerTakesShopOffline() {
        long partnerId = createPartner("Inaktiv Shop GmbH", AVAILABLE_PRODUCT);
        release(partnerId);
        setActive(partnerId, false);

        given().auth().oauth2(companyToken()).when().get(shopPath(partnerId))
                .then().statusCode(200).body("status", is("OFFLINE_INACTIVE"));
        given().when().get("/api/shop/inaktiv-shop-gmbh").then().statusCode(404);

        setActive(partnerId, true);
        given().when().get("/api/shop/inaktiv-shop-gmbh").then().statusCode(200);
    }

    @Test
    void shopWithoutAvailableArticlesIsOffline() {
        long partnerId = createPartner("Ohne Artikel KG", UNAVAILABLE_PRODUCT);
        release(partnerId);

        given().auth().oauth2(companyToken()).when().get(shopPath(partnerId))
                .then().statusCode(200).body("status", is("OFFLINE_NO_ARTICLES"));
        given().when().get("/api/shop/ohne-artikel-kg").then().statusCode(404);
    }

    @Test
    void companyChangesKennungWithValidation() {
        long partnerId = createPartner("Umbenennen Test GmbH", AVAILABLE_PRODUCT);
        long otherId = createPartner("Belegt Test GmbH");
        enable(otherId);
        release(partnerId);

        for (String invalid : new String[] {"Huemer Shop!", "api", "ab"}) {
            given().auth().oauth2(companyToken())
                    .contentType(ContentType.JSON).body(Map.of("kennung", invalid))
                    .when().put(shopPath(partnerId) + "/kennung")
                    .then().statusCode(400).body("message", notNullValue());
        }

        given().auth().oauth2(companyToken())
                .contentType(ContentType.JSON).body(Map.of("kennung", "belegt-test-gmbh"))
                .when().put(shopPath(partnerId) + "/kennung")
                .then().statusCode(409);

        given().auth().oauth2(companyToken())
                .contentType(ContentType.JSON).body(Map.of("kennung", "neuer-name"))
                .when().put(shopPath(partnerId) + "/kennung")
                .then().statusCode(200).body("kennung", is("neuer-name"));

        given().when().get("/api/shop/umbenennen-test-gmbh").then().statusCode(404);
        given().when().get("/api/shop/neuer-name").then().statusCode(200);
    }

    @Test
    void partnerSeesOwnShopButCannotChangeIdentifier() {
        String partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
        TestShops.ensureDemoEnabled(companyToken());

        given().auth().oauth2(partnerToken)
                .when().get("/api/partner/shop")
                .then().statusCode(200)
                .body("kennung", notNullValue())
                .body("status", notNullValue())
                .body("enabledAt", notNullValue())
                // Company staff logins stay internal.
                .body("enabledBy", nullValue())
                .body("revokedBy", nullValue());

        long ownId = Partner.<Partner>find("partnerNumber", "PARTNER-DEMO").firstResult().id;
        given().auth().oauth2(partnerToken)
                .contentType(ContentType.JSON).body(Map.of("kennung", "partner-eigene"))
                .when().put(shopPath(ownId) + "/kennung")
                .then().statusCode(403);
        given().auth().oauth2(partnerToken).contentType(ContentType.JSON).body("{}")
                .when().post("/api/company/shop-reviews/1/approve")
                .then().statusCode(403);
        given().auth().oauth2(partnerToken).contentType(ContentType.JSON).body("{}")
                .when().post(shopPath(ownId) + "/enable")
                .then().statusCode(403);
        given().auth().oauth2(partnerToken)
                .when().post(shopPath(ownId) + "/revoke")
                .then().statusCode(403);
        given().auth().oauth2(partnerToken).contentType(ContentType.JSON).body(Map.of("partnerIds", java.util.List.of(ownId)))
                .when().post("/api/company/shops/enable")
                .then().statusCode(403);
        given().auth().oauth2(partnerToken).when().get("/api/partner/profile")
                .then().statusCode(200).body("shopEnabled", is(true));
    }

    @Test
    void companyOverviewListsStatusPerPartner() {
        long online = createPartner("Uebersicht Online KG", AVAILABLE_PRODUCT);
        long noArticles = createPartner("Uebersicht Leer KG", UNAVAILABLE_PRODUCT);
        long notEnabled = createPartner("Uebersicht Ohne KG", AVAILABLE_PRODUCT);
        release(online);
        release(noArticles);

        given().auth().oauth2(companyToken())
                .when().get("/api/company/shops")
                .then().statusCode(200)
                .body("find { it.partnerId == " + online + " }.status", is("ONLINE"))
                .body("find { it.partnerId == " + online + " }.kennung", is("uebersicht-online-kg"))
                .body("find { it.partnerId == " + noArticles + " }.status", is("OFFLINE_NO_ARTICLES"))
                .body("find { it.partnerId == " + notEnabled + " }.status", is("NOT_ENABLED"))
                .body("find { it.partnerId == " + notEnabled + " }.kennung", nullValue());

        given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo"))
                .when().get("/api/company/shops")
                .then().statusCode(403);
    }

    @Test
    void partnerWithoutEnablementGets403AndNoRecord() {
        String partnerToken = tokens.tokenFor("partner-zwei", "partner-zwei");
        long partnerId = TestShops.partnerId("Z-0001");
        String companyZwei = tokens.tokenFor("company-zwei", "company-zwei");
        // Revoke if an earlier test enabled it, so the partner is not enabled here.
        if (!"NOT_ENABLED".equals(given().auth().oauth2(companyZwei).when().get(shopPath(partnerId))
                .then().extract().path("status"))) {
            given().auth().oauth2(companyZwei).when().post(shopPath(partnerId) + "/revoke").then().statusCode(200);
        }
        long before = QuarkusTransaction.requiringNew().call(() -> PartnerShop.count("partner.id", partnerId));

        for (String path : java.util.List.of("/api/partner/shop", "/api/partner/shop/pages", "/api/partner/shop/theme",
                "/api/partner/shop/assets", "/api/partner/shop/preview", "/api/partner/shop/templates",
                "/api/partner/shop/statistics", "/api/partner/shop/inquiries", "/api/partner/shop/inquiries/unread-count")) {
            given().auth().oauth2(partnerToken).when().get(path)
                    .then().statusCode(403).body("message", is("Der Webshop ist für Sie nicht freigeschaltet."));
        }
        given().auth().oauth2(partnerToken).contentType(ContentType.JSON).body(Map.of("draftRevision", 0))
                .when().post("/api/partner/shop/publish").then().statusCode(403);
        given().auth().oauth2(partnerToken).when().get("/api/partner/profile")
                .then().statusCode(200).body("shopEnabled", is(false));
        org.junit.jupiter.api.Assertions.assertEquals(before,
                QuarkusTransaction.requiringNew().call(() -> PartnerShop.count("partner.id", partnerId)));

        // Company actions on a not enabled shop are refused.
        given().auth().oauth2(companyZwei).contentType(ContentType.JSON)
                .body(Map.of("reason", "Bitte die Startseite überarbeiten."))
                .when().post(shopPath(partnerId) + "/takedown")
                .then().statusCode(409).body("message", is("Der Webshop ist für diesen Partner nicht freigeschaltet."));
    }

    @Test
    void revokeHidesShopKeepsDataAndReEnableNeedsRelease() {
        long partnerId = createPartner("Zuruecknehmen Test KG", AVAILABLE_PRODUCT);
        release(partnerId);
        given().when().get("/api/shop/zuruecknehmen-test-kg").then().statusCode(200);
        long pages = QuarkusTransaction.requiringNew().call(() -> ShopPage.count("shop.partner.id", partnerId));

        given().auth().oauth2(companyToken()).when().post(shopPath(partnerId) + "/revoke")
                .then().statusCode(200)
                .body("status", is("NOT_ENABLED"))
                .body("revokedBy", is("company-demo"))
                .body("revokedAt", notNullValue());
        given().when().get("/api/shop/zuruecknehmen-test-kg")
                .then().statusCode(404).body("message", is("Dieser Shop ist derzeit nicht erreichbar."));
        given().auth().oauth2(companyToken()).when().post(shopPath(partnerId) + "/revoke").then().statusCode(409);
        given().auth().oauth2(companyToken()).when().get("/api/company/shops")
                .then().statusCode(200).body("find { it.partnerId == " + partnerId + " }.status", is("NOT_ENABLED"));

        // Renewed enablement: same record, identifier and pages, but not released.
        given().auth().oauth2(companyToken()).contentType(ContentType.JSON).body("{}")
                .when().post(shopPath(partnerId) + "/enable")
                .then().statusCode(200)
                .body("kennung", is("zuruecknehmen-test-kg"))
                .body("status", is("NOT_RELEASED"))
                .body("revokedAt", nullValue());
        org.junit.jupiter.api.Assertions.assertEquals(1L,
                QuarkusTransaction.requiringNew().call(() -> PartnerShop.count("partner.id", partnerId)));
        org.junit.jupiter.api.Assertions.assertEquals(pages,
                QuarkusTransaction.requiringNew().call(() -> ShopPage.count("shop.partner.id", partnerId)));
        given().when().get("/api/shop/zuruecknehmen-test-kg").then().statusCode(404);
    }

    @Test
    void enableValidatesConfirmedIdentifier() {
        long taken = createPartner("Vergeben Kennung KG");
        long partnerId = createPartner("Neue Kennung KG");
        enable(taken);
        given().auth().oauth2(companyToken()).contentType(ContentType.JSON).body(Map.of("kennung", "api"))
                .when().post(shopPath(partnerId) + "/enable").then().statusCode(400);
        given().auth().oauth2(companyToken()).contentType(ContentType.JSON).body(Map.of("kennung", "vergeben-kennung-kg"))
                .when().post(shopPath(partnerId) + "/enable")
                .then().statusCode(409).body("message", is("Diese Kennung ist bereits vergeben."));
        given().auth().oauth2(companyToken()).contentType(ContentType.JSON).body(Map.of("kennung", "eigene-wahl"))
                .when().post(shopPath(partnerId) + "/enable")
                .then().statusCode(200).body("kennung", is("eigene-wahl"));
    }

    @Test
    void bulkEnablementSkipsEnabledAndResolvesCollisions() {
        long already = createPartner("Sammel Bereits KG");
        long first = createPartner("Sammel Gleich KG");
        long second = createPartner("Sammel Gleich KG");
        long third = createPartner("Sammel Drei KG");
        long fourth = createPartner("Sammel Vier KG");
        long foreign = TestShops.partnerId("Z-0001");
        enable(already);

        io.restassured.path.json.JsonPath result = given().auth().oauth2(companyToken()).contentType(ContentType.JSON)
                .body(Map.of("partnerIds", java.util.List.of(already, first, second, third, fourth, foreign)))
                .when().post("/api/company/shops/enable")
                .then().statusCode(200).extract().jsonPath();

        org.junit.jupiter.api.Assertions.assertEquals(4, result.getList("enabled").size());
        org.junit.jupiter.api.Assertions.assertEquals("sammel-gleich-kg",
                result.getString("enabled.find { it.partnerId == " + first + " }.kennung"));
        org.junit.jupiter.api.Assertions.assertEquals("sammel-gleich-kg-2",
                result.getString("enabled.find { it.partnerId == " + second + " }.kennung"));
        org.junit.jupiter.api.Assertions.assertEquals("bereits freigeschaltet",
                result.getString("skipped.find { it.partnerId == " + already + " }.reason"));
        org.junit.jupiter.api.Assertions.assertEquals("Sammel Bereits KG",
                result.getString("skipped.find { it.partnerId == " + already + " }.name"));
        // A partner of another company is never enabled and not named.
        org.junit.jupiter.api.Assertions.assertEquals("Partner nicht gefunden",
                result.getString("skipped.find { it.partnerId == " + foreign + " }.reason"));
        org.junit.jupiter.api.Assertions.assertNull(result.getString("skipped.find { it.partnerId == " + foreign + " }.name"));

        given().auth().oauth2(companyToken()).when().get(shopPath(third))
                .then().statusCode(200).body("status", is("NOT_RELEASED")).body("kennung", is("sammel-drei-kg"));
        given().auth().oauth2(companyToken()).contentType(ContentType.JSON).body(Map.of("partnerIds", java.util.List.of()))
                .when().post("/api/company/shops/enable").then().statusCode(400);
    }

    @Test
    void companyCannotManageForeignPartnersShop() {
        long foreign = TestShops.partnerId("Z-0001");
        given().auth().oauth2(companyToken()).contentType(ContentType.JSON).body("{}")
                .when().post(shopPath(foreign) + "/enable").then().statusCode(404);
        given().auth().oauth2(companyToken()).when().post(shopPath(foreign) + "/revoke").then().statusCode(404);
    }

    @Test
    void internalApisStayProtected() {
        given().when().get("/api/company/shops").then().statusCode(401);
        given().when().get("/api/company/partners").then().statusCode(401);
        given().when().get("/api/company/partners/1/shop").then().statusCode(401);
        given().when().get("/api/partner/shop").then().statusCode(401);
        given().when().get("/api/partner/products").then().statusCode(401);
    }

    @Test
    void unknownAndInvalidIdentifiersShareTheNeutral404() {
        given().when().get("/api/shop/gibt-es-nicht")
                .then().statusCode(404)
                .body("message", is("Dieser Shop ist derzeit nicht erreichbar."));
        given().when().get("/api/shop/UNGUELTIG!")
                .then().statusCode(404)
                .body("message", is("Dieser Shop ist derzeit nicht erreichbar."));
    }

    @Test
    void rateLimitReturns429PerClientIp() {
        String ip = "203.0.113.77";
        for (int i = 0; i < 60; i++) {
            given().header("X-Forwarded-For", ip)
                    .when().get("/api/shop/gibt-es-nicht")
                    .then().statusCode(404);
        }
        given().header("X-Forwarded-For", ip)
                .when().get("/api/shop/gibt-es-nicht")
                .then().statusCode(429)
                .header("X-Robots-Tag", "noindex")
                .body("message", is("Zu viele Anfragen. Bitte kurz warten."));

        // Another client is unaffected; a spoofed left-most entry does not dodge the limit.
        given().header("X-Forwarded-For", "203.0.113.78")
                .when().get("/api/shop/gibt-es-nicht").then().statusCode(404);
        given().header("X-Forwarded-For", "198.51.100.1, " + ip)
                .when().get("/api/shop/gibt-es-nicht").then().statusCode(429);
    }
}
