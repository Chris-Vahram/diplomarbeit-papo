package at.papo.partnerportal.customer;

import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.partner.Salutation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class KundeTest {

    private static Kunde kunde(CustomerType type, String companyName, String firstName, String lastName) {
        Kunde kunde = new Kunde();
        kunde.customerType = type;
        kunde.companyName = companyName;
        kunde.salutation = Salutation.FRAU;
        kunde.firstName = firstName;
        kunde.lastName = lastName;
        return kunde;
    }

    @Test
    void privateCustomerIsNamedByPerson() {
        Kunde kunde = kunde(CustomerType.PRIVAT, null, " Anna ", "Huber");
        assertEquals("Anna Huber", kunde.displayName());
        assertEquals("Anna Huber", kunde.personName());
        assertNull(kunde.contactLine());
    }

    @Test
    void blankFirstNameIsSkipped() {
        assertEquals("Huber", kunde(CustomerType.PRIVAT, null, " ", "Huber").displayName());
    }

    @Test
    void companyCustomerIsNamedByCompanyWithContactLine() {
        Kunde kunde = kunde(CustomerType.FIRMA, "Muster GmbH", "Anna", "Huber");
        assertEquals("Muster GmbH", kunde.displayName());
        assertEquals("Anna Huber", kunde.personName());
        assertEquals("z. Hd. Frau Anna Huber", kunde.contactLine());
    }

    @Test
    void companyWithoutNameFallsBackToPerson() {
        assertEquals("Anna Huber", kunde(CustomerType.FIRMA, " ", "Anna", "Huber").displayName());
    }

    @Test
    void effectiveDeliveryAddressPrefersDeliveryAddress() {
        Kunde kunde = kunde(CustomerType.PRIVAT, null, "Anna", "Huber");
        kunde.address = new Address("Hauptplatz 1", "4020", "Linz", "AT");
        assertSame(kunde.address, kunde.effectiveDeliveryAddress());
        kunde.deliveryAddress = new Address("Stadtplatz 2", "4600", "Wels", "AT");
        assertSame(kunde.deliveryAddress, kunde.effectiveDeliveryAddress());
    }

    @Test
    void countryLabelToleratesOtherValues() {
        assertEquals("Österreich", CustomerCountry.label("AT"));
        assertEquals("Deutschland", CustomerCountry.label("DE"));
        assertEquals("Ö", CustomerCountry.label("Ö"));
        assertNull(CustomerCountry.label(null));
    }
}
