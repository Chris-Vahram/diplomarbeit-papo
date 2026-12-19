package at.papo.partnerportal.order;

import at.papo.partnerportal.commission.CommissionMovement;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.OrderConfirmations;
import at.papo.partnerportal.support.TestCustomers;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.function.Consumer;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

// snapshot-order-addresses D5 on orders from before the change (no snapshot, no zone).
@QuarkusTest
class OrderCustomerSnapshotMigrationTest {

    @Inject
    OrderCustomerSnapshotMigrationService migrationService;

    @Inject
    EntityManager entityManager;

    @Inject
    KeycloakTestTokens tokens;

    // Creates an order, then strips its snapshot like a pre-change row and applies the customer change.
    private long legacyOrder(Consumer<Kunde> change) {
        String token = tokens.tokenFor("partner-demo", "partner-demo");
        long kundeId = TestCustomers.confirmed("PARTNER-DEMO", "Alt-" + UUID.randomUUID().toString().substring(0, 6));
        long productId = QuarkusTransaction.requiringNew().call(
                () -> Product.<Product>find("name", "Akkuschrauber 18V Set").firstResult().id);
        long orderId = given().auth().oauth2(token).contentType("application/json")
                .body(OrderConfirmations.confirm(token, "{\"kundeId\":" + kundeId + ",\"items\":[{\"productId\":"
                        + productId + ",\"quantity\":2}]}"))
                .when().post("/api/partner/orders").then().statusCode(200).extract().jsonPath().getLong("id");
        QuarkusTransaction.requiringNew().run(() -> {
            entityManager.createNativeQuery("""
                    update orders set customer_type = null, customer_company_name = null, customer_salutation = null,
                    customer_first_name = null, customer_last_name = null, billing_street = null,
                    billing_postal_code = null, billing_city = null, billing_country = null, shipping_street = null,
                    shipping_postal_code = null, shipping_city = null, shipping_country = null, price_zone = null
                    where id = ?1""").setParameter(1, orderId).executeUpdate();
            change.accept(Kunde.findById(kundeId));
        });
        return orderId;
    }

    private static Order load(long id) {
        return QuarkusTransaction.requiringNew().call(() -> Order.findById(id));
    }

    private static BigDecimal commission(long id) {
        return QuarkusTransaction.requiringNew().call(
                () -> CommissionMovement.getEntityManager().createQuery("select coalesce(sum(m.amount), 0) "
                        + "from CommissionMovement m where m.order.id = ?1", BigDecimal.class)
                        .setParameter(1, id).getSingleResult());
    }

    @Test
    void legacyOrdersGetSnapshotOnce() {
        long plain = legacyOrder(k -> { });
        long delivery = legacyOrder(k -> k.deliveryAddress = new Address("Stadtplatz 2", "4600", "Wels", "AT"));
        long noAddress = legacyOrder(k -> k.address = null);
        BigDecimal value = load(plain).orderValue;
        BigDecimal commission = commission(plain);

        migrationService.migrate();
        assertEquals(0, migrationService.migrate());

        Order first = load(plain);
        assertEquals(PriceZone.AT, first.priceZone);
        assertEquals("Linz", first.billingAddress.city);
        assertEquals("Linz", first.shippingAddress.city);
        assertEquals("Jürgen", first.customerFirstName);
        assertEquals(0, value.compareTo(first.orderValue));
        assertEquals(0, commission.compareTo(commission(plain)));

        Order second = load(delivery);
        assertEquals("Linz", second.billingAddress.city);
        assertEquals("Wels", second.shippingAddress.city);

        Order third = load(noAddress);
        assertEquals(PriceZone.AT, third.priceZone);
        assertNull(third.billingAddress);
        assertNull(third.shippingAddress);

        QuarkusTransaction.requiringNew().run(() -> {
            Kunde kunde = Order.<Order>findById(plain).kunde;
            kunde.lastName = "Geändert";
            kunde.address.city = "Steyr";
        });
        assertEquals(0, migrationService.migrate());
        Order again = load(plain);
        assertEquals("Linz", again.billingAddress.city);
        assertEquals(first.customerLastName, again.customerLastName);
    }
}
