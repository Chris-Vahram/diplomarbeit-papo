package at.papo.partnerportal.doi;

import at.papo.partnerportal.commission.CommissionRecord;
import at.papo.partnerportal.customer.DoiStatus;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.customer.KundeOrigin;
import at.papo.partnerportal.mail.OrderEmail;
import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.order.OrderItem;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.OrderConfirmations;
import at.papo.partnerportal.support.TestCustomers;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;

// customer-double-opt-in spec "Order block until DOI confirmation" and order-management
// "Order request with inline customer data" (task 5.1).
@QuarkusTest
class OrderDoiBlockTest {

    static final String BLOCKED = "Bestellung erst nach Bestätigung durch den Endkunden möglich.";

    @Inject
    KeycloakTestTokens tokens;

    String partnerToken;
    String companyToken;
    long productId;
    long partnerId;

    @BeforeEach
    void setUp() {
        partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
        companyToken = tokens.tokenFor("company-demo", "company-demo");
        productId = QuarkusTransaction.requiringNew().call(() ->
                Product.<Product>find("name", "Akkuschrauber 18V Set").firstResult().id);
        partnerId = QuarkusTransaction.requiringNew().call(() ->
                Partner.<Partner>find("partnerNumber", "PARTNER-DEMO").firstResult().id);
    }

    private String items() {
        return "\"items\":[{\"productId\":" + productId + ",\"quantity\":1}]";
    }

    private io.restassured.response.Response partnerOrder(long kundeId) {
        return given().auth().oauth2(partnerToken).contentType("application/json")
                .body(OrderConfirmations.confirm(partnerToken, "{\"kundeId\":" + kundeId + "," + items() + "}"))
                .when().post("/api/partner/orders");
    }

    private io.restassured.response.Response companyOrder(long kundeId) {
        return given().auth().oauth2(companyToken).contentType("application/json")
                .body(OrderConfirmations.confirm(companyToken, "{\"partnerId\":" + partnerId + ",\"kundeId\":" + kundeId + "," + items() + "}"))
                .when().post("/api/company/orders");
    }

    private List<Long> counts() {
        return QuarkusTransaction.requiringNew().call(() -> List.of(Order.count(), OrderItem.count(),
                CommissionRecord.count(), OrderEmail.count()));
    }

    @Test
    void unconfirmedCustomersCannotBeOrderedFor() {
        long open = TestCustomers.withStatus("PARTNER-DEMO", "Offen", "offen@example.at", DoiStatus.OFFEN);
        long expired = TestCustomers.withStatus("PARTNER-DEMO", "Abgelaufen", "abgelaufen@example.at",
                DoiStatus.ABGELAUFEN);
        List<Long> before = counts();
        for (long kundeId : new long[] {open, expired}) {
            partnerOrder(kundeId).then().statusCode(409).body("message", is(BLOCKED));
            companyOrder(kundeId).then().statusCode(409).body("message", is(BLOCKED));
        }
        assertEquals(before, counts());
    }

    @Test
    void confirmedLegacyAndShopCustomersStayOrderable() {
        long confirmed = TestCustomers.confirmed("PARTNER-DEMO", "Bestätigt Bestellung");
        long legacy = TestCustomers.confirmed("PARTNER-DEMO", "Legacy Bestellung");
        long shop = TestCustomers.confirmed("PARTNER-DEMO", "Shop Bestellung");
        QuarkusTransaction.requiringNew().run(() -> {
            Kunde.<Kunde>findById(legacy).doiLegacy = true;
            Kunde shopKunde = Kunde.findById(shop);
            shopKunde.origin = KundeOrigin.SHOP;
            shopKunde.doiStatus = null;
        });
        for (long kundeId : new long[] {confirmed, legacy, shop}) {
            partnerOrder(kundeId).then().statusCode(200);
        }
        companyOrder(confirmed).then().statusCode(200);
    }

    @Test
    void confirmedCustomerWithoutAddressIsBlocked() {
        long incomplete = TestCustomers.confirmed("PARTNER-DEMO", "Unvollständig");
        QuarkusTransaction.requiringNew().run(() -> Kunde.<Kunde>findById(incomplete).address = null);
        partnerOrder(incomplete).then().statusCode(409)
                .body("message", is("Bitte zuerst die Adresse des Endkunden ergänzen."));
    }

    @Test
    void inlineNewCustomerIsRejected() {
        long kunden = QuarkusTransaction.requiringNew().call(() -> Kunde.count());
        List<Long> before = counts();
        given().auth().oauth2(partnerToken).contentType("application/json")
                .body(OrderConfirmations.confirm(partnerToken, "{\"newKunde\":{\"lastName\":\"Inline\",\"email\":\"inline@example.at\",\"address\":"
                        + DoiTestSupport.ADDRESS + "}," + items() + "}"))
                .when().post("/api/partner/orders")
                .then().statusCode(400);
        given().auth().oauth2(companyToken).contentType("application/json")
                .body(OrderConfirmations.confirm(companyToken, "{\"partnerId\":" + partnerId + ",\"newKunde\":{\"lastName\":\"Inline\",\"address\":"
                        + DoiTestSupport.ADDRESS + "}," + items() + "}"))
                .when().post("/api/company/orders")
                .then().statusCode(400);
        assertEquals(kunden, QuarkusTransaction.requiringNew().call(() -> Kunde.count()));
        assertEquals(before, counts());
    }
}
