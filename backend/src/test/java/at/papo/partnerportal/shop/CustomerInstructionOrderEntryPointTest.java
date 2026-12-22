package at.papo.partnerportal.shop;

import at.papo.partnerportal.category.SpecialistArea;
import at.papo.partnerportal.commission.CommissionMovement;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.doi.LegalVersions;
import at.papo.partnerportal.enablement.ProductEnablement;
import at.papo.partnerportal.legal.OrderConfirmation;
import at.papo.partnerportal.mail.OrderEmail;
import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.order.OrderConfirmationRequest;
import at.papo.partnerportal.order.OrderItem;
import at.papo.partnerportal.order.OrderItemRequest;
import at.papo.partnerportal.order.OrderOrigin;
import at.papo.partnerportal.order.OrderRequest;
import at.papo.partnerportal.order.OrderService;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.OrderConfirmations;
import at.papo.partnerportal.support.TestCustomers;
import at.papo.partnerportal.training.CustomerInstruction;
import at.papo.partnerportal.training.CustomerInstructionService;
import at.papo.partnerportal.training.InstructionAssignment;
import at.papo.partnerportal.training.PartnerOwnership;
import at.papo.partnerportal.training.PartnerTraining;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class CustomerInstructionOrderEntryPointTest {

    private static final String PILOT_ARTICLES = "papo.instruction.pilot.articles";

    @Inject KeycloakTestTokens tokens;
    @Inject OrderService orderService;
    @Inject ShopOrderService shopOrderService;
    @Inject CustomerInstructionService instructionService;

    @ConfigProperty(name = "papo.shop.accounts.keycloak-url")
    String keycloakUrl;

    private long companyId;
    private long partnerId;
    private long areaId;
    private long productId;
    private long customerId;
    private String previousConfig;

    @BeforeEach
    void prepare() {
        previousConfig = System.getProperty(PILOT_ARTICLES);
        QuarkusTransaction.requiringNew().run(() -> {
            Partner seller = Partner.<Partner>find("partnerNumber", "PARTNER-DEMO").firstResult();
            partnerId = seller.id;
            companyId = seller.company.id;
            SpecialistArea area = new SpecialistArea();
            area.company = seller.company;
            area.code = "IO" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
            area.name = "Bestellanschluss " + area.code;
            area.normalizedName = area.name.toLowerCase(Locale.ROOT);
            area.persist();
            areaId = area.id;

            Product product = new Product();
            product.company = seller.company;
            product.name = "Test-Einzelartikel " + area.code;
            product.setArticleNumber(area.code);
            product.setNetPriceAt(BigDecimal.TEN, BigDecimal.valueOf(20));
            product.specialistArea = area;
            product.requiresInstruction = true;
            product.qualifiesOwnership = true;
            product.persist();
            productId = product.id;

            ProductEnablement enabled = new ProductEnablement();
            enabled.partner = seller;
            enabled.product = product;
            enabled.persist();

            LocalDate today = LocalDate.now(ZoneId.of("Europe/Vienna"));
            PartnerTraining training = new PartnerTraining();
            training.company = seller.company;
            training.partner = seller;
            training.specialistArea = area;
            training.kind = PartnerTraining.Kind.GRUNDSCHULUNG;
            training.trainedOn = today.minusDays(400);
            training.createdBy = "test";
            training.persist();

            PartnerOwnership ownership = new PartnerOwnership();
            ownership.company = seller.company;
            ownership.partner = seller;
            ownership.product = product;
            ownership.specialistArea = area;
            ownership.since = today;
            ownership.proofReference = "Testbeleg";
            ownership.createdBy = "test";
            ownership.persist();
        });
        System.setProperty(PILOT_ARTICLES, companyId + ":" + productId);
        customerId = TestCustomers.confirmed("PARTNER-DEMO", "Einschulung Bestelltest", "kundin@example.test");
    }

    @AfterEach
    void cleanup() {
        if (previousConfig == null) {
            System.clearProperty(PILOT_ARTICLES);
        } else {
            System.setProperty(PILOT_ARTICLES, previousConfig);
        }
        QuarkusTransaction.requiringNew().run(() -> {
            InstructionAssignment.delete("instruction.specialistArea.id", areaId);
            CustomerInstruction.delete("specialistArea.id", areaId);
            List<Long> orderIds = OrderItem.<OrderItem>list("product.id", productId).stream()
                    .map(item -> item.order.id).distinct().toList();
            for (Long orderId : orderIds) {
                Order order = Order.findById(orderId);
                long kundeId = order.kunde.id;
                OrderEmail.delete("order.id", orderId);
                CommissionMovement.delete("order.id", orderId);
                OrderConfirmation.delete("orderId", orderId);
                ShopOrderKey.delete("order.id", orderId);
                order.delete();
                Order.flush();
                if (kundeId != customerId) {
                    Kunde.deleteById(kundeId);
                }
            }
            Kunde.deleteById(customerId);
            PartnerOwnership.delete("product.id", productId);
            PartnerTraining.delete("specialistArea.id", areaId);
            ProductEnablement.delete("product.id", productId);
            Product.deleteById(productId);
            SpecialistArea.deleteById(areaId);
        });
    }

    @Test
    void allSupportedOrderEntryPointsStartTheSameKindOfInstruction() {
        String partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
        String companyToken = tokens.tokenFor("company-demo", "company-demo");
        Map<String, Object> item = Map.of("productId", productId, "quantity", 1);
        int partnerOrder = given().auth().oauth2(partnerToken).contentType("application/json")
                .body(OrderConfirmations.confirm(partnerToken, Map.of("kundeId", customerId, "items", List.of(item))))
                .when().post("/api/partner/orders").then().statusCode(200).extract().path("id");
        int companyOrder = given().auth().oauth2(companyToken).contentType("application/json")
                .body(OrderConfirmations.confirm(companyToken, Map.of("partnerId", partnerId, "kundeId", customerId,
                        "items", List.of(item))))
                .when().post("/api/company/orders").then().statusCode(200).extract().path("id");

        String shop = demoShop(companyToken);
        int guestOrder = given().header("X-Forwarded-For", "198.22.0.1").contentType("application/json")
                .body(checkout()).post("/api/shop/" + shop + "/orders")
                .then().statusCode(201).extract().path("orderNumber");
        String shopCustomerToken = given().contentType("application/x-www-form-urlencoded")
                .formParam("grant_type", "password").formParam("client_id", "papo-shop-frontend")
                .formParam("username", "kundin-eins@example.test").formParam("password", "kundin-eins-pw")
                .post(keycloakUrl + "/realms/papo-shop/protocol/openid-connect/token")
                .then().statusCode(200).extract().path("access_token");
        int accountOrder = given().auth().oauth2(shopCustomerToken).header("X-Forwarded-For", "198.22.0.2")
                .contentType("application/json").body(checkout()).post("/api/shop-customer/shops/" + shop + "/orders")
                .then().statusCode(201).extract().path("orderNumber");

        assertCase(partnerOrder, OrderOrigin.INTERNAL);
        assertCase(companyOrder, OrderOrigin.INTERNAL);
        assertCase(guestOrder, OrderOrigin.SHOP);
        assertCase(accountOrder, OrderOrigin.SHOP);
        given().auth().oauth2(companyToken).contentType("application/json").body(Map.of("status", "REVIEWED"))
                .put("/api/company/orders/" + partnerOrder + "/status").then().statusCode(200);
        assertCase(partnerOrder, OrderOrigin.INTERNAL);
    }

    @Test
    void concurrentDuplicateCheckoutCommitsOneOrderAndInstruction() throws Exception {
        String shop = demoShop(tokens.tokenFor("company-demo", "company-demo"));
        Map<String, Object> body = checkout();
        CyclicBarrier barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return guestCheckout(shop, body, "198.22.0.3");
            });
            var second = pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return guestCheckout(shop, body, "198.22.0.4");
            });
            int order = first.get(30, TimeUnit.SECONDS);
            assertEquals(order, second.get(30, TimeUnit.SECONDS));
            assertCase(order, OrderOrigin.SHOP);
            assertEquals(1L, QuarkusTransaction.requiringNew().call(() ->
                    CustomerInstruction.count("specialistArea.id", areaId)));
            assertEquals(1L, QuarkusTransaction.requiringNew().call(() ->
                    OrderItem.count("product.id", productId)));
        }
    }

    @Test
    void deactivationAfterInitialResolutionPreventsNewOrders() {
        demoShop(tokens.tokenFor("company-demo", "company-demo"));
        PartnerShop previouslyOnline = QuarkusTransaction.requiringNew().call(() ->
                PartnerShop.<PartnerShop>find("partner.id", partnerId).firstResult());
        try {
            ApiException internalFailure = assertThrows(ApiException.class, () ->
                    QuarkusTransaction.requiringNew().run(() -> {
                        Partner seller = Partner.findById(partnerId);
                        assertTrue(seller.active);
                        QuarkusTransaction.requiringNew().run(() ->
                                Partner.<Partner>findById(partnerId).active = false);
                        orderService.createOrder(seller, Kunde.findById(customerId),
                                List.of(new OrderItemRequest(productId, 1)), OrderOrigin.INTERNAL);
                    }));
            assertEquals(409, internalFailure.getStatus());

            ShopOrderRequest request = new ShopOrderRequest(UUID.randomUUID().toString(),
                    new ShopOrderRequest.Customer("Einschulung", "Test", "Hauptplatz 1", null, "4020", "Linz",
                            "AT", "kundin@example.test", null),
                    List.of(new ShopOrderRequest.Item(productId, 1)), null);
            ApiException shopFailure = assertThrows(ApiException.class, () ->
                    shopOrderService.submit(previouslyOnline, request, "198.22.0.5"));
            assertEquals(404, shopFailure.getStatus());
            assertEquals(PartnerShopService.NOT_REACHABLE, shopFailure.getMessage());
            assertEquals(0L, QuarkusTransaction.requiringNew().call(() -> OrderItem.count("product.id", productId)));
            assertEquals(0L, QuarkusTransaction.requiringNew().call(() ->
                    CustomerInstruction.count("specialistArea.id", areaId)));
        } finally {
            QuarkusTransaction.requiringNew().run(() -> Partner.<Partner>findById(partnerId).active = true);
        }
    }

    @Test
    void mixedLinesAndFullOrderRollbackKeepCasesAndOrderFactsConsistent() {
        List<OrderItemRequest> mixed = List.of(new OrderItemRequest(productId, 1), new OrderItemRequest(productId, 2));
        AtomicLong rolledBackOrderId = new AtomicLong();
        IllegalStateException rollback = assertThrows(IllegalStateException.class, () -> QuarkusTransaction.requiringNew().run(() -> {
            long orderId = createPortalOrder(mixed);
            rolledBackOrderId.set(orderId);
            assertEquals(1, CustomerInstruction.count("orderReference = ?1 and positionReference < 0", orderId));
            assertEquals(1, InstructionAssignment.count("instruction.orderReference = ?1", orderId));
            assertEquals(2, CommissionMovement.count("order.id", orderId));
            assertEquals(1, OrderConfirmation.count("orderId", orderId));
            assertEquals(3, OrderEmail.count("order.id", orderId));
            throw new IllegalStateException("Test-Rollback nach vollständiger Bestellanlage");
        }));
        assertEquals("Test-Rollback nach vollständiger Bestellanlage", rollback.getMessage());
        long id = rolledBackOrderId.get();
        assertTrue(id > 0);
        QuarkusTransaction.requiringNew().run(() -> {
            assertNull(Order.findById(id));
            assertEquals(0, OrderItem.count("product.id", productId));
            assertEquals(0, CustomerInstruction.count("specialistArea.id", areaId));
            assertEquals(0, InstructionAssignment.count("instruction.orderReference = ?1", id));
            assertEquals(0, CommissionMovement.count("order.id", id));
            assertEquals(0, OrderConfirmation.count("orderId", id));
            assertEquals(0, OrderEmail.count("order.id", id));
        });
    }

    @Test
    void concurrentSeparateOrdersCreateSeparateCasesAndReplayKeepsHistory() throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(2);
        List<OrderItemRequest> items = List.of(new OrderItemRequest(productId, 1));
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return QuarkusTransaction.requiringNew().call(() -> createPortalOrder(items));
            });
            var second = pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return QuarkusTransaction.requiringNew().call(() -> createPortalOrder(items));
            });
            long firstId = first.get(30, TimeUnit.SECONDS);
            long secondId = second.get(30, TimeUnit.SECONDS);
            assertNotEquals(firstId, secondId);
            assertCase(firstId, OrderOrigin.INTERNAL);
            assertCase(secondId, OrderOrigin.INTERNAL);
            QuarkusTransaction.requiringNew().run(() -> instructionService.startOrderPilot(Order.findById(firstId)));
            assertCase(firstId, OrderOrigin.INTERNAL);
            assertEquals(2L, QuarkusTransaction.requiringNew().call(() ->
                    CustomerInstruction.count("specialistArea.id", areaId)));
        }
    }

    @Test
    void configuredArticleAndOrderEntryRemainTenantScoped() {
        long[] foreign = QuarkusTransaction.requiringNew().call(() -> {
            Partner partner = Partner.<Partner>find("partnerNumber", "Z-0001").firstResult();
            return new long[] {partner.id, partner.company.id};
        });
        System.setProperty(PILOT_ARTICLES, foreign[1] + ":" + productId);
        long orderId = QuarkusTransaction.requiringNew().call(() ->
                createPortalOrder(List.of(new OrderItemRequest(productId, 1))));
        assertEquals(0L, QuarkusTransaction.requiringNew().call(() ->
                CustomerInstruction.count("orderReference = ?1", orderId)));

        System.setProperty(PILOT_ARTICLES, companyId + ":" + productId);
        long foreignCustomer = TestCustomers.confirmedFor(foreign[0], "Einschulung Fremdmandant");
        try {
            String foreignToken = tokens.tokenFor("partner-zwei", "partner-zwei");
            given().auth().oauth2(foreignToken).contentType("application/json")
                    .body(OrderConfirmations.confirm(foreignToken, Map.of("kundeId", foreignCustomer,
                            "items", List.of(Map.of("productId", productId, "quantity", 1)))))
                    .post("/api/partner/orders").then().statusCode(404);
            assertEquals(0L, QuarkusTransaction.requiringNew().call(() -> Order.count("kunde.id", foreignCustomer)));
            assertEquals(0L, QuarkusTransaction.requiringNew().call(() ->
                    CustomerInstruction.count("specialistArea.id", areaId)));
        } finally {
            QuarkusTransaction.requiringNew().run(() -> Kunde.deleteById(foreignCustomer));
        }
    }

    private long createPortalOrder(List<OrderItemRequest> items) {
        Partner seller = Partner.findById(partnerId);
        OrderConfirmationRequest confirmation = new OrderConfirmationRequest(true, true, true,
                LegalVersions.terms(seller.company), LegalVersions.withdrawal(seller.company));
        return orderService.createForPartner(seller, new OrderRequest(customerId, items, confirmation),
                new OrderService.Actor(OrderConfirmation.ActorRole.PARTNER, "test", "test")).id();
    }

    private String demoShop(String companyToken) {
        TestShops.ensureEnabled(companyToken, partnerId);
        TestShops.release(partnerId);
        return given().auth().oauth2(companyToken).get("/api/company/partners/" + partnerId + "/shop")
                .then().statusCode(200).extract().path("kennung");
    }

    private Map<String, Object> checkout() {
        return Map.of("idempotencyKey", UUID.randomUUID().toString(), "customer", Map.of(
                        "lastName", "Einschulung Bestelltest", "firstName", "Test", "street", "Hauptplatz 1",
                        "postalCode", "4020", "city", "Linz", "country", "AT", "email", "kundin@example.test"),
                "items", List.of(Map.of("articleId", productId, "quantity", 1)));
    }

    private int guestCheckout(String shop, Map<String, Object> body, String ip) {
        return given().header("X-Forwarded-For", ip).contentType("application/json").body(body)
                .post("/api/shop/" + shop + "/orders").then().statusCode(201).extract().path("orderNumber");
    }

    private void assertCase(long orderId, OrderOrigin origin) {
        QuarkusTransaction.requiringNew().run(() -> {
            Order order = Order.findById(orderId);
            assertEquals(origin, order.origin);
            assertEquals(1, order.items.size());
            CustomerInstruction instruction = CustomerInstruction.find(
                    "orderReference = ?1 and positionReference = ?2", order.id, -order.items.getFirst().id).firstResult();
            assertNotNull(instruction);
            assertEquals(companyId, instruction.company.id);
            assertEquals(partnerId, instruction.seller.id);
            assertEquals(partnerId, instruction.assignedPartner.id);
            assertEquals(areaId, instruction.specialistArea.id);
            assertEquals(CustomerInstruction.Status.ZUGETEILT, instruction.status);
            assertEquals(1, InstructionAssignment.count("instruction", instruction));
            assertEquals(1, CommissionMovement.count("order = ?1 and kind = ?2", order, CommissionMovement.Kind.SALE));
            assertEquals(1, CommissionMovement.count("order", order));
            assertEquals(origin == OrderOrigin.INTERNAL ? 1 : 0, OrderConfirmation.count("orderId", orderId));
        });
    }
}
