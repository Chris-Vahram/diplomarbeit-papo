package at.papo.partnerportal.order;

import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.OrderConfirmations;
import at.papo.partnerportal.support.TestCustomers;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.function.Consumer;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

// Price zone per portal order (snapshot-order-addresses D3).
@QuarkusTest
class OrderPriceZoneTest {

    @Inject
    KeycloakTestTokens tokens;

    private String partner() {
        return tokens.tokenFor("partner-demo", "partner-demo");
    }

    // Article enabled for partner-demo; AT net 10.00 / 20 %, DE net 9.50 / 19 % when withDe.
    private int article(boolean withDe) {
        String company = tokens.tokenFor("company-demo", "company-demo");
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        int id = given().auth().oauth2(company).contentType("application/json")
                .body("{\"name\":\"Zone " + suffix + "\",\"articleNumber\":\"ZONE-" + suffix + "\",\"productGroup\":\"A\","
                        + "\"netPrice\":10.00,\"taxRatePercent\":20,"
                        + (withDe ? "\"netPriceDe\":9.50,\"taxRateDe\":19," : "") + "\"available\":true}")
                .when().post("/api/company/products")
                .then().statusCode(200).extract().path("id");
        long partnerId = QuarkusTransaction.requiringNew().call(
                () -> Partner.<Partner>find("partnerNumber", "PARTNER-DEMO").firstResult().id);
        given().auth().oauth2(company).when().put("/api/company/partners/" + partnerId + "/products/" + id)
                .then().statusCode(204);
        return id;
    }

    private long customer(Consumer<Kunde> change) {
        long id = TestCustomers.confirmed("PARTNER-DEMO", "Zone-" + UUID.randomUUID());
        QuarkusTransaction.requiringNew().run(() -> change.accept(Kunde.findById(id)));
        return id;
    }

    private io.restassured.response.ValidatableResponse order(long kundeId, int productId) {
        return given().auth().oauth2(partner()).contentType("application/json")
                .body(OrderConfirmations.confirm(partner(), "{\"kundeId\":" + kundeId
                        + ",\"items\":[{\"productId\":" + productId + ",\"quantity\":1}]}"))
                .when().post("/api/partner/orders").then();
    }

    private static Order stored(int orderId) {
        return QuarkusTransaction.requiringNew().call(() -> {
            Order order = Order.findById((long) orderId);
            order.items.size();
            return order;
        });
    }

    @Test
    void austrianCustomerUsesZoneAt() {
        int orderId = order(customer(k -> { }), article(true)).statusCode(200)
                .body("orderValue", is(12.0f)).extract().path("id");
        Order order = stored(orderId);
        assertEquals(PriceZone.AT, order.priceZone);
        OrderItem item = order.items.get(0);
        assertEquals(0, new BigDecimal("10.00").compareTo(item.unitNetSnapshot));
        assertEquals(0, new BigDecimal("20").compareTo(item.taxRatePercentSnapshot));
        assertEquals(0, new BigDecimal("12.00").compareTo(item.unitPriceSnapshot));
    }

    @Test
    void germanDeliveryCountryUsesZoneDe() {
        long kundeId = customer(k -> k.deliveryAddress = new Address("Marktstraße 3", "80331", "München", "DE"));
        int orderId = order(kundeId, article(true)).statusCode(200)
                .body("orderValue", is(11.31f))
                // Commission is PP-based and independent of the zone; this article has no PP.
                .body("commissionValue", is(0.0f))
                .extract().path("id");
        Order order = stored(orderId);
        assertEquals(PriceZone.DE, order.priceZone);
        OrderItem item = order.items.get(0);
        assertEquals(0, new BigDecimal("9.50").compareTo(item.unitNetSnapshot));
        assertEquals(0, new BigDecimal("19").compareTo(item.taxRatePercentSnapshot));
        assertEquals(0, new BigDecimal("11.31").compareTo(item.unitPriceSnapshot));
        assertEquals("Linz", order.billingAddress.city);
        assertEquals("München", order.shippingAddress.city);
    }

    @Test
    void articleWithoutDeZoneIsRejectedForGermanCustomer() {
        long kundeId = customer(k -> k.address.country = "DE");
        int productId = article(false);
        order(kundeId, productId).statusCode(409)
                .body("message", is("Für " + QuarkusTransaction.requiringNew().call(
                        () -> ((at.papo.partnerportal.product.Product) at.papo.partnerportal.product.Product
                                .findById((long) productId)).name) + " ist kein Preis für Deutschland hinterlegt."));
        assertEquals(0L, QuarkusTransaction.requiringNew().call(() -> Order.count("kunde.id", kundeId)));
    }

    @Test
    void unclearCountryBlocksOrdering() {
        long kundeId = customer(k -> k.address.country = "Ö");
        order(kundeId, article(true)).statusCode(409)
                .body("message", is("Bitte zuerst das Land des Endkunden ergänzen."));
        assertEquals(0L, QuarkusTransaction.requiringNew().call(() -> Order.count("kunde.id", kundeId)));
    }

    @Test
    void shopCustomerWithUnclearCountryBlocksPortalOrder() {
        long kundeId = customer(k -> {
            k.origin = at.papo.partnerportal.customer.KundeOrigin.SHOP;
            k.doiStatus = null;
            k.address.country = "Ö";
        });
        order(kundeId, article(true)).statusCode(409)
                .body("message", is("Bitte zuerst das Land des Endkunden ergänzen."));
    }

    @Test
    void catalogShowsDerivedGermanGrossPrice() {
        int withDe = article(true);
        int withoutDe = article(false);
        given().auth().oauth2(partner()).when().get("/api/partner/products").then().statusCode(200)
                .body("find { it.id == " + withDe + " }.price", is(12.0f))
                .body("find { it.id == " + withDe + " }.grossPriceDe", is(11.31f))
                .body("find { it.id == " + withDe + " }.taxRateDe", is(19.0f))
                .body("find { it.id == " + withoutDe + " }.grossPriceDe", nullValue());
    }
}
