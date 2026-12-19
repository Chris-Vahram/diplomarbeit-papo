package at.papo.partnerportal.order;

import at.papo.partnerportal.commission.CommissionMovement;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.customer.OwnCustomerService;
import at.papo.partnerportal.legal.OrderConfirmation;
import at.papo.partnerportal.mail.OrderEmail;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.OrderConfirmations;
import at.papo.partnerportal.support.TestCommission;
import at.papo.partnerportal.support.TestCustomers;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// partner-own-order spec plus the own-order deltas of career-levels, commission-models,
// commission-ledger, order-management, partner-dashboard and data-export.
@QuarkusTest
class OwnOrderTest {

    @Inject
    KeycloakTestTokens tokens;

    @Inject
    OrderService orderService;

    // Enablements on partner-demo would leak into catalogue counts of later test classes.
    private final List<long[]> enabled = new ArrayList<>();

    @AfterEach
    void disableArticles() {
        for (long[] pair : enabled) {
            given().auth().oauth2(company()).when().delete("/api/company/partners/" + pair[0] + "/products/" + pair[1])
                    .then().statusCode(204);
        }
        enabled.clear();
    }

    private String company() {
        return tokens.tokenFor("company-demo", "company-demo");
    }

    private String partner() {
        return tokens.tokenFor("partner-demo", "partner-demo");
    }

    private static long demoId() {
        return QuarkusTransaction.requiringNew().call(() ->
                Partner.<Partner>find("partnerNumber", "PARTNER-DEMO").firstResult().id);
    }

    private static long ownCustomer(long partnerId) {
        return QuarkusTransaction.requiringNew().call(() -> OwnCustomerService.find(Partner.findById(partnerId)).id);
    }

    private int article(long partnerId, String net, String pp, String qp, Integer model, String netDe) {
        String number = "OWN-" + UUID.randomUUID().toString().substring(0, 8);
        int id = given().auth().oauth2(company()).contentType(ContentType.JSON)
                .body("{\"name\":\"Eigen " + number + "\",\"articleNumber\":\"" + number + "\",\"productGroup\":\"A\","
                        + "\"netPrice\":" + net + ",\"pp\":" + pp + ",\"qp\":" + qp + ",\"commissionModelId\":" + model
                        + (netDe == null ? "" : ",\"netPriceDe\":" + netDe + ",\"taxRateDe\":19") + "}")
                .when().post("/api/company/products").then().statusCode(200).extract().path("id");
        given().auth().oauth2(company()).when().put("/api/company/partners/" + partnerId + "/products/" + id)
                .then().statusCode(204);
        enabled.add(new long[] {partnerId, id});
        return id;
    }

    private int lowestLevel() {
        return given().auth().oauth2(company()).when().get("/api/company/career-levels")
                .then().statusCode(200).extract().path("[0].id");
    }

    private void rate(int model, String sales, String own) {
        given().auth().oauth2(company()).contentType(ContentType.JSON)
                .body("{\"salesPercent\":" + sales + ",\"trainingBonusPercent\":0,\"ownDiscountPercent\":" + own + "}")
                .when().put("/api/company/career-levels/" + lowestLevel() + "/rates/" + model).then().statusCode(200);
    }

    private int model(String code, String sales, String threshold) {
        int id = TestCommission.model(company(), code + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase(),
                sales);
        if (threshold != null) {
            Map<String, Object> model = given().auth().oauth2(company()).when().get("/api/company/commission-models")
                    .then().extract().jsonPath().getMap("find { it.id == " + id + " }");
            given().auth().oauth2(company()).contentType(ContentType.JSON)
                    .body(Map.of("code", model.get("code"), "name", model.get("name"), "active", true,
                            "ownDiscountThresholdPp", new BigDecimal(threshold)))
                    .when().put("/api/company/commission-models/" + id).then().statusCode(200);
        }
        return id;
    }

    private Map<String, Object> ownOrder(long kundeId, int productId, int quantity) {
        return given().auth().oauth2(partner()).contentType(ContentType.JSON)
                .body(Map.of("kundeId", kundeId, "items", List.of(Map.of("productId", productId, "quantity", quantity))))
                .when().post("/api/partner/orders").then().statusCode(200).extract().jsonPath().getMap("");
    }

    private void fulfil(long orderId) {
        for (String status : List.of("REVIEWED", "FULFILLED")) {
            given().auth().oauth2(company()).contentType(ContentType.JSON).body(Map.of("status", status))
                    .when().put("/api/company/orders/" + orderId + "/status").then().statusCode(200);
        }
    }

    // A partner without login, ordering through the service as itself (Actor PARTNER).
    private long freshPartner(String phone, String country) {
        Map<String, Object> body = new HashMap<>(Map.of(
                "partnerNumber", "P-OWN-" + UUID.randomUUID().toString().substring(0, 6), "salutation", "HERR",
                "firstName", "Otto", "lastName", "Eigen", "email", "otto.eigen@example.at",
                "address", Map.of("street", "Eigenweg 1", "postalCode", "4020", "city", "Linz", "country", country),
                "taxIdentifier", Map.of("country", "AT", "type", "VAT_ID", "value", "ATU66666666")));
        if (phone != null) {
            body.put("phone", phone);
        }
        return given().auth().oauth2(company()).contentType(ContentType.JSON).body(body)
                .when().post("/api/company/partners").then().statusCode(200).extract().jsonPath().getLong("id");
    }

    private OrderDto orderAs(long partnerId, int productId, int quantity) {
        long kunde = ownCustomer(partnerId);
        return QuarkusTransaction.requiringNew().call(() -> orderService.createForPartner(Partner.findById(partnerId),
                new OrderRequest(kunde, List.of(new OrderItemRequest((long) productId, quantity)), null),
                new OrderService.Actor(OrderConfirmation.ActorRole.PARTNER, "test-subject", "test")));
    }

    private static OrderItem line(long orderId) {
        return QuarkusTransaction.requiringNew().call(() -> {
            OrderItem item = OrderItem.<OrderItem>find("order.id", orderId).firstResult();
            OrderItem.getEntityManager().detach(item);
            return item;
        });
    }

    @Test
    void ownOrderFollowsSalesRateWithoutConfirmationAndBooksNoCommission() {
        long partnerId = demoId();
        int model = model("OWN-VITAL", "20", null);
        int productId = article(partnerId, "50", "12.50", "5", model, null);
        Map<String, Object> order = ownOrder(ownCustomer(partnerId), productId, 2);
        long orderId = ((Number) order.get("id")).longValue();
        assertEquals("OWN", order.get("purpose"));
        assertNull(order.get("customerEmailNotice"));

        OrderItem item = line(orderId);
        assertEquals(0, new BigDecimal("20.00").compareTo(item.ownDiscountPercent));
        assertEquals(0, new BigDecimal("50.0000").compareTo(item.undiscountedNetSnapshot));
        assertEquals(0, new BigDecimal("40.0000").compareTo(item.unitNetSnapshot));
        assertEquals(0, new BigDecimal("48.00").compareTo(item.unitPriceSnapshot));
        QuarkusTransaction.requiringNew().run(() -> {
            Order stored = Order.findById(orderId);
            assertEquals(0, new BigDecimal("80.00").compareTo(stored.netValue));
            assertEquals(0, OrderConfirmation.count("orderId", orderId));
            CommissionMovement movement = CommissionMovement.find("order.id", orderId).firstResult();
            assertEquals(0, new BigDecimal("25.00").compareTo(movement.pp));
            assertEquals(0, new BigDecimal("10.00").compareTo(movement.qp));
            assertEquals(0, movement.ratePercent.signum());
            assertEquals(0, movement.amount.signum());
            // Only the partner notice and the company notice; no customer mail (D10).
            assertEquals(0, OrderEmail.count("order.id = ?1 and recipientRole = ?2", orderId,
                    OrderEmail.RecipientRole.CUSTOMER));
            assertEquals(1, OrderEmail.count("order.id = ?1 and recipientRole = ?2", orderId,
                    OrderEmail.RecipientRole.PARTNER));
        });
        given().auth().oauth2(partner()).when().get("/api/partner/orders?purpose=OWN").then().statusCode(200)
                .body("id", hasItem((int) orderId)).body("purpose", everyItem(is("OWN")))
                .body("find { it.id == " + orderId + " }.ownDiscountValue", is(20.0f))
                .body("find { it.id == " + orderId + " }.items[0].ownDiscountPercent", is(20.0f));
        given().auth().oauth2(company()).when().get("/api/company/orders?purpose=CUSTOMER").then().statusCode(200)
                .body("id", not(hasItem((int) orderId)));

        // Shipping confirmation goes to the partner (D10).
        fulfil(orderId);
        QuarkusTransaction.requiringNew().run(() -> {
            assertEquals(0, OrderEmail.count("order.id = ?1 and recipientRole = ?2", orderId,
                    OrderEmail.RecipientRole.CUSTOMER));
            assertEquals(1, OrderEmail.count("order.id = ?1 and type = ?2 and recipientRole = ?3", orderId,
                    OrderEmail.Type.SHIPPING_CONFIRMATION, OrderEmail.RecipientRole.PARTNER));
        });

        // Later rate change keeps the stored line (D6).
        rate(model, "30", "null");
        assertEquals(0, new BigDecimal("20.00").compareTo(line(orderId).ownDiscountPercent));

        // CSV export: Art and Eigenrabatt (data-export).
        String csv = new String(given().auth().oauth2(company()).when().get("/api/company/orders/export")
                .then().statusCode(200).extract().asByteArray(), StandardCharsets.UTF_8);
        assertTrue(csv.contains("\"Art\";\"Eigenrabatt\""), csv.lines().findFirst().orElse(""));
        assertTrue(csv.lines().anyMatch(row -> row.endsWith("\"Abgeschlossen\";\"Eigenbestellung\";\"20,00\"")));
    }

    @Test
    void overrideResetAndRateRange() {
        long partnerId = demoId();
        int model = model("OWN-OVR", "20", null);
        rate(model, "20", "25");
        given().auth().oauth2(company()).when().get("/api/company/career-levels/rates").then().statusCode(200)
                .body("find { it.commissionModelId == " + model + " }.ownDiscountPercent", is(25.0f))
                .body("find { it.commissionModelId == " + model + " }.effectiveOwnDiscountPercent", is(25.0f));
        int productId = article(partnerId, "10", "1", "1", model, null);
        long first = ((Number) ownOrder(ownCustomer(partnerId), productId, 1).get("id")).longValue();
        assertEquals(0, new BigDecimal("25.00").compareTo(line(first).ownDiscountPercent));

        // Clearing the override follows the sales rate again, including a later sales change.
        rate(model, "22", "null");
        given().auth().oauth2(company()).when().get("/api/company/career-levels/rates").then().statusCode(200)
                .body("find { it.commissionModelId == " + model + " }.ownDiscountPercent", nullValue())
                .body("find { it.commissionModelId == " + model + " }.effectiveOwnDiscountPercent", is(22.0f));
        long second = ((Number) ownOrder(ownCustomer(partnerId), productId, 1).get("id")).longValue();
        assertEquals(0, new BigDecimal("22.00").compareTo(line(second).ownDiscountPercent));

        for (String bad : List.of("101", "-1")) {
            given().auth().oauth2(company()).contentType(ContentType.JSON)
                    .body("{\"salesPercent\":10,\"trainingBonusPercent\":0,\"ownDiscountPercent\":" + bad + "}")
                    .when().put("/api/company/career-levels/" + lowestLevel() + "/rates/" + model)
                    .then().statusCode(400).body("message", is("Der Satz muss zwischen 0 und 100 % liegen."));
        }
    }

    @Test
    void thresholdValidationAndArticleWithoutModel() {
        int model = model("OWN-NEG", "10", null);
        given().auth().oauth2(company()).contentType(ContentType.JSON)
                .body(Map.of("code", "OWN-NEG-X", "name", "Negativ", "ownDiscountThresholdPp", -1))
                .when().put("/api/company/commission-models/" + model).then().statusCode(400)
                .body("message", is("Die Schwelle darf nicht negativ sein."));
        long partnerId = demoId();
        int productId = article(partnerId, "10", "1", "1", null, null);
        long orderId = ((Number) ownOrder(ownCustomer(partnerId), productId, 1).get("id")).longValue();
        assertEquals(0, line(orderId).ownDiscountPercent.signum());
        assertEquals(0, new BigDecimal("10.0000").compareTo(line(orderId).unitNetSnapshot));
    }

    @Test
    void thresholdCumulativePpAndStartValueHistory() {
        long partnerId = freshPartner("+43 660 2222222", "Österreich");
        int model = model("OWN-PHYS", "15", "15000");
        int device = article(partnerId, "100", "1000", "0", model, null);
        int customerArticle = article(partnerId, "1", "5000", "0", null, null);

        // Start value with mandatory reason and history (BR-27).
        given().auth().oauth2(company()).contentType(ContentType.JSON).body(Map.of("startPp", 12000))
                .when().put("/api/company/partners/" + partnerId + "/own-purchase/start").then().statusCode(400)
                .body("message", is("Bitte einen Grund angeben."));
        given().auth().oauth2(company()).contentType(ContentType.JSON)
                .body(Map.of("startPp", 12000, "reason", "Altaufträge bis 2026"))
                .when().put("/api/company/partners/" + partnerId + "/own-purchase/start").then().statusCode(200)
                .body("history[0].previousPp", is(0.0f)).body("history[0].newPp", is(12000.0f))
                .body("history[0].reason", is("Altaufträge bis 2026"))
                .body("progress.cumulativePp", is(12000.0f));
        given().auth().oauth2(tokens.tokenFor("company-zwei", "company-zwei"))
                .when().get("/api/company/partners/" + partnerId + "/own-purchase").then().statusCode(404);
        given().auth().oauth2(partner()).contentType(ContentType.JSON).body(Map.of("startPp", 1, "reason", "Selbst"))
                .when().put("/api/company/partners/" + partnerId + "/own-purchase/start").then().statusCode(403);

        // Below threshold: 12000 + 2000 fulfilled = 14000 < 15000 -> no discount.
        OrderDto first = orderAs(partnerId, device, 2);
        assertEquals(0, line(first.id()).ownDiscountPercent.signum());
        fulfil(first.id());
        // A submitted own order and a fulfilled customer order do not count.
        orderAs(partnerId, device, 3);
        long customer = TestCustomers.confirmedFor(partnerId, "Fremd");
        OrderDto customerOrder = QuarkusTransaction.requiringNew().call(() -> orderService.createForPartner(
                Partner.findById(partnerId), new OrderRequest(customer,
                        List.of(new OrderItemRequest((long) customerArticle, 1)), confirmation()),
                new OrderService.Actor(OrderConfirmation.ActorRole.PARTNER, "test-subject", "test")));
        assertEquals(OrderPurpose.CUSTOMER, customerOrder.purpose());
        assertNull(line(customerOrder.id()).ownDiscountPercent);
        fulfil(customerOrder.id());
        assertEquals(0, new BigDecimal("14000.00").compareTo(QuarkusTransaction.requiringNew().call(() ->
                OwnPurchaseService.cumulativePp(Partner.findById(partnerId)))));

        // The order reaching the threshold stays undiscounted; the next one after its fulfilment is.
        OrderDto reaching = orderAs(partnerId, device, 1);
        assertEquals(0, line(reaching.id()).ownDiscountPercent.signum());
        fulfil(reaching.id());
        OrderDto after = orderAs(partnerId, device, 1);
        assertEquals(0, new BigDecimal("15.00").compareTo(line(after.id()).ownDiscountPercent));
        given().auth().oauth2(company()).when().get("/api/company/partners/" + partnerId + "/own-purchase")
                .then().statusCode(200).body("progress.cumulativePp", is(15000.0f))
                .body("progress.thresholds.find { it.commissionModelId == " + model + " }.reached", is(true));
    }

    private static OrderConfirmationRequest confirmation() {
        return new OrderConfirmationRequest(true, true, true,
                at.papo.partnerportal.doi.LegalVersions.terms(Partner.<Partner>find("partnerNumber", "PARTNER-DEMO")
                        .firstResult().company),
                at.papo.partnerportal.doi.LegalVersions.withdrawal(Partner.<Partner>find("partnerNumber", "PARTNER-DEMO")
                        .firstResult().company));
    }

    @Test
    void missingMasterDataBlocksOnBothPaths() {
        long partnerId = freshPartner(null, "Österreich");
        int productId = article(partnerId, "10", "1", "1", null, null);
        long kunde = ownCustomer(partnerId);
        try {
            orderAs(partnerId, productId, 1);
            throw new AssertionError("expected 409");
        } catch (at.papo.partnerportal.common.ApiException e) {
            assertEquals(409, e.getStatus());
            assertEquals("Bitte zuerst Ihre Stammdaten ergänzen.", e.getMessage());
        }
        given().auth().oauth2(company()).contentType(ContentType.JSON)
                .body(Map.of("partnerId", partnerId, "kundeId", kunde,
                        "items", List.of(Map.of("productId", productId, "quantity", 1))))
                .when().post("/api/company/orders").then().statusCode(409)
                .body("message", is("Bitte zuerst die Stammdaten des Partners ergänzen."));
        assertEquals(0L, (long) QuarkusTransaction.requiringNew().call(() -> Order.count("partner.id", partnerId)));
        assertEquals(0L, (long) QuarkusTransaction.requiringNew().call(() ->
                CommissionMovement.count("partner.id", partnerId)));
    }

    // Scope extension 19.12.2026 (D11): the company enters an own order on the partner's behalf.
    @Test
    void companyEntersOwnOrderWithoutConfirmation() {
        long partnerId = demoId();
        int model = model("OWN-CO", "20", null);
        int productId = article(partnerId, "50", "10", "4", model, null);
        given().auth().oauth2(company()).when().get("/api/company/partners/" + partnerId + "/products")
                .then().statusCode(200)
                .body("find { it.productId == " + productId + " }.ownDiscountPercent", is(20.0f));
        Map<String, Object> order = given().auth().oauth2(company()).contentType(ContentType.JSON)
                .body(Map.of("partnerId", partnerId, "kundeId", ownCustomer(partnerId),
                        "items", List.of(Map.of("productId", productId, "quantity", 1))))
                .when().post("/api/company/orders").then().statusCode(200)
                .body("purpose", is("OWN")).body("enteredByRole", is("COMPANY"))
                .body("enteredByLogin", is("company-demo")).body("ownDiscountValue", is(10.0f))
                .extract().jsonPath().getMap("");
        long orderId = ((Number) order.get("id")).longValue();
        assertEquals(0, new BigDecimal("40.0000").compareTo(line(orderId).unitNetSnapshot));
        QuarkusTransaction.requiringNew().run(() -> {
            assertEquals(0, OrderConfirmation.count("orderId", orderId));
            assertEquals(0, ((CommissionMovement) CommissionMovement.find("order.id", orderId).firstResult()).amount.signum());
            assertEquals(0, OrderEmail.count("order.id = ?1 and recipientRole = ?2", orderId,
                    OrderEmail.RecipientRole.CUSTOMER));
            OrderEmail notice = OrderEmail.find("order.id = ?1 and recipientRole = ?2", orderId,
                    OrderEmail.RecipientRole.PARTNER).firstResult();
            String html = at.papo.partnerportal.mail.OrderEmailTestSupport.render(notice);
            assertTrue(html.contains("in Ihrem Namen erfasst"), html);
        });
        // Partners see the role, never the company login.
        given().auth().oauth2(partner()).when().get("/api/partner/orders").then().statusCode(200)
                .body("find { it.id == " + orderId + " }.enteredByRole", is("COMPANY"))
                .body("find { it.id == " + orderId + " }.enteredByLogin", nullValue());
        given().auth().oauth2(company()).when().get("/api/company/orders?purpose=OWN").then().statusCode(200)
                .body("find { it.id == " + orderId + " }.enteredByLogin", is("company-demo"));
    }

    @Test
    void shopCannotPlaceOwnOrder() {
        long partnerId = demoId();
        int productId = article(partnerId, "10", "1", "1", null, null);
        long kunde = ownCustomer(partnerId);
        try {
            QuarkusTransaction.requiringNew().call(() -> orderService.createOrder(Partner.findById(partnerId),
                    Kunde.findById(kunde), List.of(new OrderItemRequest((long) productId, 1)), OrderOrigin.SHOP));
            throw new AssertionError("expected 400");
        } catch (at.papo.partnerportal.common.ApiException e) {
            assertEquals(400, e.getStatus());
            assertEquals("Eigenbestellungen sind im Webshop nicht möglich.", e.getMessage());
        }
    }

    @Test
    void discountOnGermanPriceZone() {
        long partnerId = freshPartner("+49 30 1234567", "DE");
        int model = model("OWN-DE", "10", null);
        int productId = article(partnerId, "50", "1", "1", model, "30");
        OrderDto order = orderAs(partnerId, productId, 1);
        assertEquals(PriceZone.DE, order.priceZone());
        OrderItem item = line(order.id());
        assertEquals(0, new BigDecimal("30.0000").compareTo(item.undiscountedNetSnapshot));
        assertEquals(0, new BigDecimal("27.0000").compareTo(item.unitNetSnapshot));
        assertEquals(0, new BigDecimal("32.13").compareTo(item.unitPriceSnapshot));
    }

    @Test
    void dashboardSeparatesOwnOrdersAndCustomerExportMarksOwnCustomer() {
        long partnerId = demoId();
        Map<String, Object> before = given().auth().oauth2(partner()).when().get("/api/partner/dashboard")
                .then().statusCode(200).extract().jsonPath().getMap("");
        int productId = article(partnerId, "10", "1", "1", null, null);
        long orderId = ((Number) ownOrder(ownCustomer(partnerId), productId, 1).get("id")).longValue();
        fulfil(orderId);
        given().auth().oauth2(partner()).when().get("/api/partner/dashboard").then().statusCode(200)
                .body("fulfilledOrderCount", is(before.get("fulfilledOrderCount")))
                .body("totalRevenue", is(before.get("totalRevenue")))
                .body("ownOrderCount", is(((Number) before.get("ownOrderCount")).intValue() + 1));

        long ownId = ownCustomer(partnerId);
        byte[] file = given().auth().oauth2(company()).contentType(ContentType.JSON)
                .body(Map.of("customerIds", List.of(ownId))).post("/api/company/customers/export")
                .then().statusCode(200).extract().asByteArray();
        try (var workbook = org.apache.poi.ss.usermodel.WorkbookFactory.create(new java.io.ByteArrayInputStream(file))) {
            var sheet = workbook.getSheet("Daten");
            var header = sheet.getRow(0);
            int last = header.getLastCellNum() - 1;
            assertEquals("Herkunft", header.getCell(last).getStringCellValue());
            assertEquals("Eigenbedarf", sheet.getRow(1).getCell(last).getStringCellValue());
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        QuarkusTransaction.requiringNew().run(() -> assertNull(((Kunde) Kunde.findById(ownId)).doiStatus));
    }
}
