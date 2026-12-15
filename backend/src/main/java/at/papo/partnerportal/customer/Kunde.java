package at.papo.partnerportal.customer;

import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.partner.Salutation;
import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(indexes = @Index(name = "idx_kunde_account_subject", columnList = "accountSubject"))
public class Kunde extends PanacheEntity {

    @Column(nullable = false)
    public String lastName;

    // Nullable columns (add-customer-double-opt-in D8): an expired DOI removes the address while
    // name and e-mail stay. Requests still require a complete address.
    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "street", column = @Column(name = "street", length = 512)),
            @AttributeOverride(name = "postalCode", column = @Column(name = "postalCode")),
            @AttributeOverride(name = "city", column = @Column(name = "city")),
            @AttributeOverride(name = "country", column = @Column(name = "country"))
    })
    public Address address;

    public String firstName;

    public String email;

    public String phone;

    // Master data of add-customer-master-data (D1). All columns nullable so legacy rows and shop
    // customers stay valid; required-ness of portal customers lives in KundeService.
    // CustomerMasterDataMigrationService backfills PRIVAT.
    @Enumerated(EnumType.STRING)
    @Column(name = "customer_type", length = 10)
    public CustomerType customerType = CustomerType.PRIVAT;

    @Column(name = "company_name")
    public String companyName;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    public Salutation salutation;

    @Enumerated(EnumType.STRING)
    @Column(length = 2)
    public CustomerLanguage language;

    // Different delivery address ("Lieferadresse weicht ab"); null = deliver to the billing address.
    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "street", column = @Column(name = "delivery_street", length = 512, nullable = true)),
            @AttributeOverride(name = "postalCode", column = @Column(name = "delivery_postal_code", nullable = true)),
            @AttributeOverride(name = "city", column = @Column(name = "delivery_city", nullable = true)),
            @AttributeOverride(name = "country", column = @Column(name = "delivery_country", nullable = true))
    })
    public Address deliveryAddress;

    // Null for customers created before add-customer-master-data ("vor Einführung erfasst").
    @Column(name = "created_at")
    public Instant createdAt;

    // Creating/owning partner — Kunde records are scoped per partner, see design.md.
    @ManyToOne(optional = false)
    public Partner ownerPartner;

    // PORTAL or SHOP (customer-management "Customer origin"). Nullable in DDL for Hibernate update on
    // existing rows; OriginMigrationService backfills PORTAL.
    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    public KundeOrigin origin = KundeOrigin.PORTAL;

    // OIDC subject of the papo-shop customer account that placed the shop order
    // (add-shop-customer-accounts); null for guests and portal customers. Cleared when the
    // account is deleted, the Kunde itself stays as the partner's business record.
    @Column(length = 64)
    public String accountSubject;

    // DOI state of a portal customer (add-customer-double-opt-in D1); null for shop customers.
    // doiDeadline is the end of the current link: 14 days after creation, 7 days after a reminder.
    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    public DoiStatus doiStatus;

    public Instant doiDeadline;

    public Instant doiConfirmedAt;

    public Instant doiExpiredAt;

    public Instant doiReminderSentAt;

    // Portal customer from before the DOI, confirmed by migration without authorization record.
    @Column(nullable = false, columnDefinition = "boolean not null default false")
    public boolean doiLegacy;

    // Name shown everywhere (customer-management "Customer display name"): company name for FIRMA,
    // otherwise first and last name.
    public String displayName() {
        if (customerType == CustomerType.FIRMA && companyName != null && !companyName.isBlank()) {
            return companyName.strip();
        }
        return personName();
    }

    // First and last name, blanks skipped; for FIRMA the contact person (mail greeting).
    public String personName() {
        return join(firstName, lastName);
    }

    // "z. Hd. Frau Anna Huber" below the company name in address blocks; null for PRIVAT.
    public String contactLine() {
        if (customerType != CustomerType.FIRMA) {
            return null;
        }
        String person = join(salutation == null ? null : salutation.label, firstName, lastName);
        return person.isEmpty() ? null : "z. Hd. " + person;
    }

    public Address effectiveDeliveryAddress() {
        return deliveryAddress != null ? deliveryAddress : address;
    }

    private static String join(String... parts) {
        StringBuilder text = new StringBuilder();
        for (String part : parts) {
            if (part != null && !part.isBlank()) {
                text.append(text.isEmpty() ? "" : " ").append(part.strip());
            }
        }
        return text.toString();
    }
}
