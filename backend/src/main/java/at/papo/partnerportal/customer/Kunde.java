package at.papo.partnerportal.customer;

import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.partner.Partner;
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
            @AttributeOverride(name = "street", column = @Column(name = "street")),
            @AttributeOverride(name = "houseNumber", column = @Column(name = "houseNumber")),
            @AttributeOverride(name = "postalCode", column = @Column(name = "postalCode")),
            @AttributeOverride(name = "city", column = @Column(name = "city")),
            @AttributeOverride(name = "country", column = @Column(name = "country"))
    })
    public Address address;

    public String firstName;

    public String email;

    public String phone;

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
}
