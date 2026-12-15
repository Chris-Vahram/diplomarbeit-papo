package at.papo.partnerportal.order;

import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.customer.CustomerType;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.partner.Salutation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;

class OrderSnapshotTest {

    private static Kunde kunde(CustomerType type, String companyName) {
        Kunde kunde = new Kunde();
        kunde.customerType = type;
        kunde.companyName = companyName;
        kunde.salutation = Salutation.FRAU;
        kunde.firstName = "Anna";
        kunde.lastName = "Huber";
        kunde.address = new Address("Hauptplatz 1", "4020", "Linz", "AT");
        return kunde;
    }

    @Test
    void privateCustomerWithoutDeliveryAddress() {
        Kunde kunde = kunde(CustomerType.PRIVAT, null);
        Order order = new Order();
        order.snapshotCustomer(kunde);

        assertEquals("Anna Huber", order.customerDisplayName());
        assertNull(order.customerContactLine());
        assertEquals("Linz", order.billingAddress.city);
        assertEquals("Linz", order.shippingAddress.city);
        assertNotSame(kunde.address, order.billingAddress);
        assertNotSame(order.billingAddress, order.shippingAddress);
        assertEquals(PriceZone.AT, PriceZone.forPortal(kunde));
    }

    @Test
    void companyCustomerWithDeliveryAddress() {
        Kunde kunde = kunde(CustomerType.FIRMA, "Muster GmbH");
        kunde.deliveryAddress = new Address("Marktstraße 3", "80331", "München", "DE");
        Order order = new Order();
        order.snapshotCustomer(kunde);

        assertEquals("Muster GmbH", order.customerDisplayName());
        assertEquals("z. Hd. Frau Anna Huber", order.customerContactLine());
        assertEquals("Anna Huber", order.customerPersonName());
        assertEquals("Linz", order.billingAddress.city);
        assertEquals("München", order.shippingAddress.city);
        assertEquals(PriceZone.DE, PriceZone.forPortal(kunde));
    }

    @Test
    void laterCustomerEditDoesNotChangeSnapshot() {
        Kunde kunde = kunde(CustomerType.PRIVAT, null);
        Order order = new Order();
        order.snapshotCustomer(kunde);
        kunde.lastName = "Maier";
        kunde.address.city = "Wels";

        assertEquals("Anna Huber", order.customerDisplayName());
        assertEquals("Linz", order.billingAddress.city);
    }

    @Test
    void customerWithoutAddressKeepsEmptySnapshot() {
        Kunde kunde = kunde(CustomerType.PRIVAT, null);
        kunde.address = null;
        Order order = new Order();
        order.snapshotCustomer(kunde);

        assertNull(order.billingAddress);
        assertNull(order.shippingAddress);
        assertEquals(PriceZone.AT, PriceZone.forPortal(kunde));
    }
}
