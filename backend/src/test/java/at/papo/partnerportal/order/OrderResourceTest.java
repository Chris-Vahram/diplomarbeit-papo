package at.papo.partnerportal.order;

import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.OrderConfirmations;
import at.papo.partnerportal.support.TestCommission;
import at.papo.partnerportal.support.TestCustomers;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import jakarta.inject.Inject;

import java.util.Comparator;
import java.util.List;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class OrderResourceTest {

    private static final String ADDRESS_JSON = "{\"street\":\"Teststr.\","
            + "\"postalCode\":\"4020\",\"city\":\"Linz\",\"country\":\"Österreich\"}";

    @Inject
    KeycloakTestTokens tokens;

    private long enabledProductId() {
        // Seeded enabled for PARTNER-DEMO (partner-demo) - see DemoDataSeeder.
        return Product.<Product>find("name", "Akkuschrauber 18V Set").firstResult().id;
    }

    private long partner1001Id() {
        return Partner.<Partner>find("partnerNumber", "PARTNER-DEMO").firstResult().id;
    }

    private long partner1002Id() {
        return Partner.<Partner>find("partnerNumber", "P-1002").firstResult().id;
    }

    @Test
    void partnerCreatesOrderWithNewCustomer() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");
        long productId = enabledProductId();

        given().auth().oauth2(token).contentType("application/json")
                .body(OrderConfirmations.confirm(token, "{\"kundeId\":" + TestCustomers.confirmed("PARTNER-DEMO", "Mustermann") + ","
                        + "\"items\":[{\"productId\":" + productId + ",\"quantity\":2}]}"))
                .when().post("/api/partner/orders")
                .then().statusCode(200)
                .body("status", is("SUBMITTED"))
                .body("orderValue", is(258.0f))
                .body("netValue", is(215.0f))
                .body("taxValue", is(43.0f))
                .body("items[0].taxRatePercentSnapshot", is(20.0f))
                // Seeded article without commission model: no commission, still provisional.
                .body("commissionPercentUsed", org.hamcrest.Matchers.nullValue())
                .body("commissionValue", is(0.0f))
                .body("commissionProvisional", is(true))
                .body("kunde.lastName", is("Mustermann"))
                .body("items.size()", is(1));
    }

    // Creates an article with the given net price/rate, PP 50 and a commission model at
    // salesPercent, and enables it for partner-demo.
    private int enabledArticle(String name, String price, int taxRate, String salesPercent) {
        String companyToken = tokens.tokenFor("company-demo", "company-demo");
        String code = "ORD-" + name.replaceAll("[^A-Za-z0-9]", "-");
        int model = TestCommission.model(companyToken, code, salesPercent);
        int id = given().auth().oauth2(companyToken).contentType("application/json")
                .body("{\"name\":\"" + name + "\",\"articleNumber\":\"" + code + "\",\"productGroup\":\"A\",\"netPrice\":" + price + ",\"available\":true,\"taxRatePercent\":"
                        + taxRate + ",\"pp\":50,\"commissionModelId\":" + model + "}")
                .when().post("/api/company/products")
                .then().statusCode(200).extract().path("id");
        given().auth().oauth2(companyToken)
                .when().put("/api/company/partners/" + partner1001Id() + "/products/" + id)
                .then().statusCode(204);
        return id;
    }

    private int orderOne(int productId) {
        return given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo")).contentType("application/json")
                .body(OrderConfirmations.confirm(tokens.tokenFor("partner-demo", "partner-demo"), "{\"kundeId\":" + TestCustomers.confirmed("PARTNER-DEMO", "Steuer") + ","
                        + "\"items\":[{\"productId\":" + productId + ",\"quantity\":1}]}"))
                .when().post("/api/partner/orders")
                .then().statusCode(200).extract().path("id");
    }

    // commission spec: PP 50 at 10 % gives 5.00, regardless of net price and USt.
    @Test
    void commissionIsCalculatedOnPpNotOnTheOrderValue() {
        int productId = enabledArticle("Provisionstest 120", "100.00", 20, "10");
        int orderId = orderOne(productId);

        given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo"))
                .when().get("/api/partner/orders")
                .then().statusCode(200)
                .body("find { it.id == " + orderId + " }.orderValue", is(120.0f))
                .body("find { it.id == " + orderId + " }.netValue", is(100.0f))
                .body("find { it.id == " + orderId + " }.taxValue", is(20.0f))
                .body("find { it.id == " + orderId + " }.commissionValue", is(5.0f))
                .body("find { it.id == " + orderId + " }.commissionPercentUsed", org.hamcrest.Matchers.nullValue());
    }

    @Test
    void laterPriceAndRateChangesLeaveOrderAndCommissionUnchanged() {
        int productId = enabledArticle("Snapshottest 113", "100.00", 13, "10");
        int orderId = orderOne(productId);
        String companyToken = tokens.tokenFor("company-demo", "company-demo");
        int model = given().auth().oauth2(companyToken).when().get("/api/company/products/" + productId)
                .then().extract().path("commissionModelId");
        TestCommission.rate(companyToken, model, "30");

        given().auth().oauth2(tokens.tokenFor("company-demo", "company-demo")).contentType("application/json")
                .body("{\"name\":\"Snapshottest 113\",\"articleNumber\":\"ORD-Snapshottest-113\",\"productGroup\":\"A\",\"netPrice\":200.00,\"available\":true,\"taxRatePercent\":0}")
                .when().put("/api/company/products/" + productId)
                .then().statusCode(200);

        given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo"))
                .when().get("/api/partner/orders")
                .then().statusCode(200)
                .body("find { it.id == " + orderId + " }.orderValue", is(113.0f))
                .body("find { it.id == " + orderId + " }.netValue", is(100.0f))
                .body("find { it.id == " + orderId + " }.taxValue", is(13.0f))
                .body("find { it.id == " + orderId + " }.items[0].unitPriceSnapshot", is(113.0f))
                .body("find { it.id == " + orderId + " }.items[0].taxRatePercentSnapshot", is(13.0f))
                .body("find { it.id == " + orderId + " }.commissionValue", is(5.0f));
    }

    @Test
    void multiQuantityOrderUsesNetSnapshotAndZoneAt() {
        String companyToken = tokens.tokenFor("company-demo", "company-demo");
        // PP 4.50 x 3 = 13.50 at 24.05 % = 3.24675, rounded half-up per line to 3.25.
        int model = TestCommission.model(companyToken, "ORD-NETTO", "24.05");
        int id = given().auth().oauth2(companyToken).contentType("application/json")
                .body("{\"commissionModelId\":" + model + ",\"name\":\"Nettotest 10825\",\"articleNumber\":\"ORD-Nettotest-10825\",\"productGroup\":\"B\","
                        + "\"netPrice\":10.825,\"taxRatePercent\":20,\"netPriceDe\":9.50,\"taxRateDe\":19,"
                        + "\"pp\":4.5,\"qp\":3,\"available\":true}")
                .when().post("/api/company/products")
                .then().statusCode(200)
                .body("price", is(12.99f))
                .extract().path("id");
        given().auth().oauth2(companyToken)
                .when().put("/api/company/partners/" + partner1001Id() + "/products/" + id)
                .then().statusCode(204);
        int orderId = given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo")).contentType("application/json")
                .body(OrderConfirmations.confirm(tokens.tokenFor("partner-demo", "partner-demo"), "{\"kundeId\":" + TestCustomers.confirmed("PARTNER-DEMO", "Netto") + ","
                        + "\"items\":[{\"productId\":" + id + ",\"quantity\":3}]}"))
                .when().post("/api/partner/orders")
                .then().statusCode(200).extract().path("id");

        given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo"))
                .when().get("/api/partner/orders")
                .then().statusCode(200)
                .body("find { it.id == " + orderId + " }.orderValue", is(38.97f))
                .body("find { it.id == " + orderId + " }.netValue", is(32.48f))
                .body("find { it.id == " + orderId + " }.taxValue", is(6.49f))
                .body("find { it.id == " + orderId + " }.items[0].unitNetPrice", is(10.825f))
                .body("find { it.id == " + orderId + " }.items[0].taxRatePercentSnapshot", is(20.0f))
                .body("find { it.id == " + orderId + " }.commissionValue", is(3.25f));

        QuarkusTransaction.requiringNew().run(() -> {
            OrderItem item = OrderItem.<OrderItem>find("order.id", (long) orderId).firstResult();
            assertEquals(0, new java.math.BigDecimal("10.8250").compareTo(item.unitNetSnapshot));
            assertEquals(0, new java.math.BigDecimal("4.50").compareTo(item.ppSnapshot));
            assertEquals(0, new java.math.BigDecimal("3.00").compareTo(item.qpSnapshot));
            assertEquals(at.papo.partnerportal.product.ProductGroup.B, item.productGroupSnapshot);
            // Order-time facts (D12): model code, no Fachbereich, instruction still open.
            assertEquals("ORD-NETTO", item.commissionModelCode);
            assertEquals(null, item.specialistArea);
            assertEquals(null, item.requiresInstructionSnapshot);
            at.papo.partnerportal.commission.CommissionMovement movement = at.papo.partnerportal.commission
                    .CommissionMovement.find("orderItem", item).firstResult();
            assertEquals(0, new java.math.BigDecimal("13.50").compareTo(movement.pp));
            assertEquals(0, new java.math.BigDecimal("9.00").compareTo(movement.qp));
            assertEquals(0, new java.math.BigDecimal("24.05").compareTo(movement.ratePercent));
            assertEquals(0, new java.math.BigDecimal("3.25").compareTo(movement.amount));
            assertEquals("Stufe 1", movement.levelName);
            assertEquals("ORD-NETTO", movement.modelCode);
            assertEquals(at.papo.partnerportal.commission.CommissionMovement.Status.VORLAEUFIG, movement.status);
        });
    }

    @Test
    void partnerCannotOrderNonEnabledProduct() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");
        long notEnabledProductId = Product.<Product>find("name", "Kabeltrommel 25m").firstResult().id;

        given().auth().oauth2(token).contentType("application/json")
                .body(OrderConfirmations.confirm(token, "{\"kundeId\":" + TestCustomers.confirmed("PARTNER-DEMO", "Mustermann") + ","
                        + "\"items\":[{\"productId\":" + notEnabledProductId + ",\"quantity\":1}]}"))
                .when().post("/api/partner/orders")
                .then().statusCode(400);
    }

    @Test
    void partnerCannotOrderUnavailableProductEvenIfEnabled() {
        String companyToken = tokens.tokenFor("company-demo", "company-demo");
        long partnerId = partner1001Id();
        long unavailableProductId = Product.<Product>find("name", "Wasserwaage 100cm").firstResult().id;

        given().auth().oauth2(companyToken)
                .when().put("/api/company/partners/" + partnerId + "/products/" + unavailableProductId)
                .then().statusCode(204);

        String partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
        given().auth().oauth2(partnerToken).contentType("application/json")
                .body(OrderConfirmations.confirm(partnerToken, "{\"kundeId\":" + TestCustomers.confirmed("PARTNER-DEMO", "Mustermann") + ","
                        + "\"items\":[{\"productId\":" + unavailableProductId + ",\"quantity\":1}]}"))
                .when().post("/api/partner/orders")
                .then().statusCode(400);

        // Restore seeded enablement state so later tests (e.g. dashboard enabled-product count)
        // aren't polluted by this test's temporary enablement.
        given().auth().oauth2(companyToken)
                .when().delete("/api/company/partners/" + partnerId + "/products/" + unavailableProductId)
                .then().statusCode(204);
    }

    @Test
    void partnerOrderWithExcessiveQuantityIsRejected() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");
        long productId = enabledProductId();

        given().auth().oauth2(token).contentType("application/json")
                .body(OrderConfirmations.confirm(token, "{\"kundeId\":" + TestCustomers.confirmed("PARTNER-DEMO", "Mustermann") + ","
                        + "\"items\":[{\"productId\":" + productId + ",\"quantity\":10001}]}"))
                .when().post("/api/partner/orders")
                .then().statusCode(400);
    }

    @Test
    void partnerOrderWithoutItemsIsRejected() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");

        given().auth().oauth2(token).contentType("application/json")
                .body(OrderConfirmations.confirm(token, "{\"kundeId\":" + TestCustomers.confirmed("PARTNER-DEMO", "Mustermann") + ",\"items\":[]}"))
                .when().post("/api/partner/orders")
                .then().statusCode(400);
    }

    @Test
    void companySeesAllOrdersAndAdvancesStatus() {
        String partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
        long productId = enabledProductId();

        int orderId = given().auth().oauth2(partnerToken).contentType("application/json")
                .body(OrderConfirmations.confirm(partnerToken, "{\"kundeId\":" + TestCustomers.confirmed("PARTNER-DEMO", "Firmenkunde") + ","
                        + "\"items\":[{\"productId\":" + productId + ",\"quantity\":1}]}"))
                .when().post("/api/partner/orders")
                .then().statusCode(200)
                .extract().path("id");

        String companyToken = tokens.tokenFor("company-demo", "company-demo");

        given().auth().oauth2(companyToken)
                .when().get("/api/company/orders")
                .then().statusCode(200)
                .body("size()", greaterThanOrEqualTo(1));

        given().auth().oauth2(partnerToken).contentType("application/json")
                .body("{\"status\":\"REVIEWED\"}")
                .when().put("/api/company/orders/" + orderId + "/status")
                .then().statusCode(403);

        // Full workflow per order-management spec: submitted -> reviewed -> fulfilled.
        given().auth().oauth2(companyToken).contentType("application/json")
                .body("{\"status\":\"REVIEWED\"}")
                .when().put("/api/company/orders/" + orderId + "/status")
                .then().statusCode(200)
                .body("status", is("REVIEWED"));

        given().auth().oauth2(companyToken).contentType("application/json")
                .body("{\"status\":\"FULFILLED\"}")
                .when().put("/api/company/orders/" + orderId + "/status")
                .then().statusCode(200)
                .body("status", is("FULFILLED"));
    }

    @Test
    void companyStatusChangeIsForwardOnly() {
        String partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
        long productId = enabledProductId();

        int orderId = given().auth().oauth2(partnerToken).contentType("application/json")
                .body(OrderConfirmations.confirm(partnerToken, "{\"kundeId\":" + TestCustomers.confirmed("PARTNER-DEMO", "Statustest") + ","
                        + "\"items\":[{\"productId\":" + productId + ",\"quantity\":1}]}"))
                .when().post("/api/partner/orders")
                .then().statusCode(200)
                .extract().path("id");

        String companyToken = tokens.tokenFor("company-demo", "company-demo");

        // Skip: submitted -> fulfilled directly is rejected, order stays submitted.
        given().auth().oauth2(companyToken).contentType("application/json")
                .body("{\"status\":\"FULFILLED\"}")
                .when().put("/api/company/orders/" + orderId + "/status")
                .then().statusCode(400);

        given().auth().oauth2(companyToken)
                .when().get("/api/company/orders")
                .then().statusCode(200)
                .body("find { it.id == " + orderId + " }.status", is("SUBMITTED"));

        given().auth().oauth2(companyToken).contentType("application/json")
                .body("{\"status\":\"REVIEWED\"}")
                .when().put("/api/company/orders/" + orderId + "/status")
                .then().statusCode(200)
                .body("status", is("REVIEWED"));

        given().auth().oauth2(companyToken).contentType("application/json")
                .body("{\"status\":\"FULFILLED\"}")
                .when().put("/api/company/orders/" + orderId + "/status")
                .then().statusCode(200)
                .body("status", is("FULFILLED"));

        // Revert: fulfilled -> reviewed is rejected, order stays fulfilled.
        given().auth().oauth2(companyToken).contentType("application/json")
                .body("{\"status\":\"REVIEWED\"}")
                .when().put("/api/company/orders/" + orderId + "/status")
                .then().statusCode(400);

        given().auth().oauth2(companyToken)
                .when().get("/api/company/orders")
                .then().statusCode(200)
                .body("find { it.id == " + orderId + " }.status", is("FULFILLED"));
    }

    @Test
    void unseenCountEndpointRequiresCompanyRoleAndReturnsCorrectCount() {
        String partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
        long productId = enabledProductId();

        given().auth().oauth2(partnerToken)
                .when().get("/api/company/orders/unseen-count")
                .then().statusCode(403);

        String companyToken = tokens.tokenFor("company-demo", "company-demo");
        long before = given().auth().oauth2(companyToken)
                .when().get("/api/company/orders/unseen-count")
                .then().statusCode(200)
                .extract().as(Long.class);

        int orderId = given().auth().oauth2(partnerToken).contentType("application/json")
                .body(OrderConfirmations.confirm(partnerToken, "{\"kundeId\":" + TestCustomers.confirmed("PARTNER-DEMO", "Unseen-Count") + ","
                        + "\"items\":[{\"productId\":" + productId + ",\"quantity\":1}]}"))
                .when().post("/api/partner/orders")
                .then().statusCode(200)
                .extract().path("id");

        long afterOrder = given().auth().oauth2(companyToken)
                .when().get("/api/company/orders/unseen-count")
                .then().statusCode(200)
                .extract().as(Long.class);
        org.junit.jupiter.api.Assertions.assertEquals(before + 1, afterOrder);

        given().auth().oauth2(companyToken)
                .when().put("/api/company/orders/" + orderId + "/seen")
                .then().statusCode(200);

        long afterSeen = given().auth().oauth2(companyToken)
                .when().get("/api/company/orders/unseen-count")
                .then().statusCode(200)
                .extract().as(Long.class);
        org.junit.jupiter.api.Assertions.assertEquals(before, afterSeen);
    }

    @Test
    void partnerSeesOnlyOwnOrders() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");

        given().auth().oauth2(token)
                .when().get("/api/partner/orders")
                .then().statusCode(200);
    }

    @Test
    void partnerSeesNewestOwnOrdersFirst() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");
        long productId = enabledProductId();

        for (String lastName : List.of("Sortierung-A", "Sortierung-B")) {
            given().auth().oauth2(token).contentType("application/json")
                    .body(OrderConfirmations.confirm(token, "{\"kundeId\":" + TestCustomers.confirmed("PARTNER-DEMO", lastName) + ","
                            + "\"items\":[{\"productId\":" + productId + ",\"quantity\":1}]}"))
                    .when().post("/api/partner/orders")
                    .then().statusCode(200);
        }

        io.restassured.path.json.JsonPath orders = given().auth().oauth2(token)
                .when().get("/api/partner/orders")
                .then().statusCode(200)
                .extract().jsonPath();

        List<Integer> ids = orders.getList("id", Integer.class);
        List<Integer> partnerIds = orders.getList("partnerId", Integer.class);
        assertEquals(ids.stream().sorted(Comparator.reverseOrder()).toList(), ids);
        assertTrue(partnerIds.stream().allMatch(id -> id == partner1001Id()));
    }

    @Test
    void newOrderIsUnseenByDefaultAndSeenEndpointFlipsIt() {
        String partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
        long productId = enabledProductId();

        int orderId = given().auth().oauth2(partnerToken).contentType("application/json")
                .body(OrderConfirmations.confirm(partnerToken, "{\"kundeId\":" + TestCustomers.confirmed("PARTNER-DEMO", "Ungesehen") + ","
                        + "\"items\":[{\"productId\":" + productId + ",\"quantity\":1}]}"))
                .when().post("/api/partner/orders")
                .then().statusCode(200)
                .body("seenByCompany", is(false))
                .extract().path("id");

        String companyToken = tokens.tokenFor("company-demo", "company-demo");

        given().auth().oauth2(companyToken)
                .when().put("/api/company/orders/" + orderId + "/seen")
                .then().statusCode(200)
                .body("seenByCompany", is(true));

        given().auth().oauth2(companyToken)
                .when().get("/api/company/orders")
                .then().statusCode(200)
                .body("find { it.id == " + orderId + " }.seenByCompany", is(true));
    }

    @Test
    void companyCreatesOrderForPartner() {
        String companyToken = tokens.tokenFor("company-demo", "company-demo");
        long partnerId = partner1001Id();
        long productId = enabledProductId();

        given().auth().oauth2(companyToken).contentType("application/json")
                .body(OrderConfirmations.confirm(companyToken, "{\"partnerId\":" + partnerId + ",\"kundeId\":" + TestCustomers.confirmedFor(partnerId, "Firmenanlage") + ",\"items\":[{\"productId\":" + productId + ",\"quantity\":1}]}"))
                .when().post("/api/company/orders")
                .then().statusCode(200)
                .body("status", is("SUBMITTED"))
                .body("kunde.lastName", is("Firmenanlage"))
                .body("partnerId", is((int) partnerId));
    }

    @Test
    void companyOrderCreationRejectsMissingPartner() {
        String companyToken = tokens.tokenFor("company-demo", "company-demo");

        given().auth().oauth2(companyToken).contentType("application/json")
                .body(OrderConfirmations.confirm(companyToken, "{\"partnerId\":999999,\"kundeId\":" + TestCustomers.confirmed("PARTNER-DEMO", "Unbekannt") + ",\"items\":[{\"productId\":" + enabledProductId() + ",\"quantity\":1}]}"))
                .when().post("/api/company/orders")
                .then().statusCode(404);
    }

    @Test
    void companyOrderCreationRejectsEmptyItemsLikePartnerFlow() {
        String companyToken = tokens.tokenFor("company-demo", "company-demo");
        long partnerId = partner1001Id();

        given().auth().oauth2(companyToken).contentType("application/json")
                .body(OrderConfirmations.confirm(companyToken, "{\"partnerId\":" + partnerId + ",\"kundeId\":" + TestCustomers.confirmedFor(partnerId, "Leer") + ",\"items\":[]}"))
                .when().post("/api/company/orders")
                .then().statusCode(400);
    }

    @Test
    void companyCannotSelectAnotherPartnersKundeForManualOrder() {
        String partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
        long kundeId = TestCustomers.confirmed("PARTNER-DEMO", "Scope-Test");

        String companyToken = tokens.tokenFor("company-demo", "company-demo");

        // kundeId belongs to PARTNER-DEMO, but the order is created for P-1002 — must be rejected,
        // matching the same ownership check the partner's own flow enforces.
        given().auth().oauth2(companyToken).contentType("application/json")
                .body(OrderConfirmations.confirm(companyToken, "{\"partnerId\":" + partner1002Id() + ",\"kundeId\":" + kundeId
                        + ",\"items\":[{\"productId\":" + enabledProductId() + ",\"quantity\":1}]}"))
                .when().post("/api/company/orders")
                .then().statusCode(404);
    }

    @Test
    void companyCannotCreateManualOrderForInactivePartner() {
        String companyToken = tokens.tokenFor("company-demo", "company-demo");
        long partnerId = partner1001Id();

        io.restassured.path.json.JsonPath current = given().auth().oauth2(companyToken)
                .when().get("/api/company/partners/" + partnerId)
                .then().statusCode(200)
                .extract().jsonPath();

        java.util.Map<String, Object> updateBody = new java.util.HashMap<>();
        updateBody.put("partnerNumber", current.getString("partnerNumber"));
        updateBody.put("companyName", current.getString("companyName"));
        updateBody.put("firstName", current.getString("firstName"));
        updateBody.put("lastName", current.getString("lastName"));
        updateBody.put("address", current.getMap("address"));
        updateBody.put("email", current.getString("email"));
        updateBody.put("phone", current.getString("phone"));
        updateBody.put("taxIdentifier", current.getMap("taxIdentifier"));

        updateBody.put("active", false);
        given().auth().oauth2(companyToken).contentType("application/json")
                .body(updateBody)
                .when().put("/api/company/partners/" + partnerId)
                .then().statusCode(200)
                .body("active", is(false));

        try {
            given().auth().oauth2(companyToken).contentType("application/json")
                    .body(OrderConfirmations.confirm(companyToken, "{\"partnerId\":" + partnerId + ",\"kundeId\":" + TestCustomers.confirmedFor(partnerId, "Inaktiv-Test") + ",\"items\":[{\"productId\":" + enabledProductId() + ",\"quantity\":1}]}"))
                    .when().post("/api/company/orders")
                    .then().statusCode(409);
        } finally {
            // Restore seeded active state so later tests aren't polluted (same pattern as
            // partnerCannotOrderUnavailableProductEvenIfEnabled's enablement restore above).
            updateBody.put("active", true);
            given().auth().oauth2(companyToken).contentType("application/json")
                    .body(updateBody)
                    .when().put("/api/company/partners/" + partnerId)
                    .then().statusCode(200)
                    .body("active", is(true));
        }
    }

    @Test
    void companyFetchesPartnersCustomersScopedToThatPartner() {
        TestCustomers.confirmed("PARTNER-DEMO", "Listen-Test");

        String companyToken = tokens.tokenFor("company-demo", "company-demo");
        given().auth().oauth2(companyToken)
                .when().get("/api/company/partners/" + partner1001Id() + "/customers")
                .then().statusCode(200)
                .body("find { it.lastName == 'Listen-Test' }", org.hamcrest.Matchers.notNullValue());
    }
}
