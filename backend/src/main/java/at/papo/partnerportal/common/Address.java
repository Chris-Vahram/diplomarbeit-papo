package at.papo.partnerportal.common;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

// Shared address for Kunde and Partner (postal-address spec): "Straße und Hausnummer" is one
// field (street); the old houseNumber column is joined into it by PartnerMasterDataMigrationService.
// Mandatory-ness is enforced at the request-record level (@NotBlank), not here.
@Embeddable
public class Address {

    @Column(nullable = false)
    public String street;

    @Column(nullable = false)
    public String postalCode;

    @Column(nullable = false)
    public String city;

    @Column(nullable = false)
    public String country;

    public Address() {
    }

    public Address(String street, String postalCode, String city, String country) {
        this.street = street;
        this.postalCode = postalCode;
        this.city = city;
        this.country = country;
    }
}
