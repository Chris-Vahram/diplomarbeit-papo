package at.papo.partnerportal.customer;

import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.partner.Partner;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

import java.time.Instant;

// The partner's own customer "Eigenbedarf" (partner-own-order D1/D2): one Kunde with origin SELF per
// partner, mirrored from the partner master data on every partner write in the same transaction.
// It has no DOI status and is never edited directly, so the copy cannot drift.
@ApplicationScoped
public class OwnCustomerService {

    public static final String PARTNER_EDIT_REJECTED = "Eigenbedarf wird aus Ihren Stammdaten übernommen.";
    public static final String COMPANY_EDIT_REJECTED = "Eigenbedarf wird aus den Partnerdaten übernommen.";

    // Creates the own customer if missing and copies the partner data into it. The partner must be
    // persisted (the Kunde references it).
    @Transactional
    public Kunde sync(Partner partner) {
        Kunde kunde = find(partner);
        if (kunde == null) {
            kunde = new Kunde();
            kunde.ownerPartner = partner;
            kunde.origin = KundeOrigin.SELF;
            kunde.createdAt = Instant.now();
        }
        boolean firma = partner.companyName != null && !partner.companyName.isBlank();
        kunde.customerType = firma ? CustomerType.FIRMA : CustomerType.PRIVAT;
        kunde.companyName = firma ? partner.companyName.strip() : null;
        kunde.salutation = partner.salutation;
        kunde.firstName = partner.firstName;
        kunde.lastName = lastName(partner);
        kunde.email = partner.email;
        kunde.phone = partner.phone;
        kunde.address = copy(partner.address);
        kunde.deliveryAddress = null;
        kunde.language = CustomerLanguage.DE;
        kunde.doiStatus = null;
        if (!kunde.isPersistent()) {
            kunde.persist();
        }
        return kunde;
    }

    public static Kunde find(Partner partner) {
        return Kunde.find("ownerPartner = ?1 and origin = ?2", partner, KundeOrigin.SELF).firstResult();
    }

    // Data an own order needs (partner-own-order "Own order needs complete master data").
    public static boolean complete(Kunde kunde) {
        Address address = kunde.address;
        return !isBlank(kunde.email) && !isBlank(kunde.phone) && address != null && !isBlank(address.street)
                && !isBlank(address.postalCode) && !isBlank(address.city) && CustomerCountry.isValid(address.country);
    }

    // Kunde.lastName is mandatory; legacy partners without person name fall back to the company name.
    private static String lastName(Partner partner) {
        if (!isBlank(partner.lastName)) {
            return partner.lastName;
        }
        return !isBlank(partner.companyName) ? partner.companyName.strip() : partner.partnerNumber;
    }

    // Partner countries are free text; a recognisable AT/DE value is stored as code like portal customers.
    private static Address copy(Address address) {
        if (address == null) {
            return null;
        }
        String country = CustomerCountry.parse(address.country);
        return new Address(address.street, address.postalCode, address.city,
                country == null ? address.country : country);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
