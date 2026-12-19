package at.papo.partnerportal.order;

import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.customer.CustomerNames;
import at.papo.partnerportal.customer.CustomerType;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.partner.Salutation;
import at.papo.partnerportal.product.ArticleTax;
import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

// "ORDER" is a reserved SQL word in PostgreSQL — mapped to table "orders", see CONVENTIONS.md.
@Entity
@Table(name = "orders")
public class Order extends PanacheEntity {

    @Column(nullable = false)
    public LocalDate orderDate = LocalDate.now();

    @ManyToOne(optional = false)
    public Partner partner;

    @ManyToOne(optional = false)
    public Kunde kunde;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public OrderStatus status = OrderStatus.SUBMITTED;

    // Derived from order items at creation time, not recomputed later.
    @Column(nullable = false, precision = 10, scale = 2)
    public BigDecimal orderValue;

    // Net value and USt amount derived at creation from the item snapshots (orderValue = gross,
    // netValue + taxValue = orderValue). Nullable in DDL for Hibernate update on existing rows;
    // ArticleTaxMigrationService backfills them.
    @Column(precision = 10, scale = 2)
    public BigDecimal netValue;

    @Column(precision = 10, scale = 2)
    public BigDecimal taxValue;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    public List<OrderItem> items = new ArrayList<>();

    // Company-side unseen/seen tracking (order-notifications spec). Only one
    // company role exists, so a single flag is enough — see design.md.
    @Column(nullable = false)
    public boolean seenByCompany = false;

    // INTERNAL or SHOP (order-management "Order origin"). Nullable in DDL for Hibernate update on
    // existing rows; OriginMigrationService backfills INTERNAL.
    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    public OrderOrigin origin = OrderOrigin.INTERNAL;

    // CUSTOMER or OWN (partner-own-order D3), derived on the server from kunde.origin == SELF.
    // Nullable in DDL for Hibernate update on existing rows; OwnCustomerMigrationService backfills
    // CUSTOMER.
    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    public OrderPurpose purpose = OrderPurpose.CUSTOMER;

    // Who entered an own order (partner-own-order D11): own orders have no OrderConfirmation, so
    // role, login and time live here. Null for customer orders.
    @Enumerated(EnumType.STRING)
    @Column(name = "entered_by_role", length = 10)
    public at.papo.partnerportal.legal.OrderConfirmation.ActorRole enteredByRole;

    @Column(name = "entered_by_login", length = 255)
    public String enteredByLogin;

    @Column(name = "entered_at")
    public java.time.Instant enteredAt;

    // AGB and Widerrufsbelehrung versions valid for this order (order-confirmation-with-legal-consent
    // D4): the confirmed ones for portal orders, the current ones for shop orders. The customer
    // confirmation links these versions. null for orders from before the change.
    @Column(length = 32)
    public String termsVersion;

    @Column(length = 32)
    public String withdrawalVersion;

    // Customer at submission (snapshot-order-addresses D1): views, documents, mails and exports read
    // these, never the live Kunde. price_zone null = not yet snapshotted (legacy row before
    // OrderCustomerSnapshotMigrationService).
    @Enumerated(EnumType.STRING)
    @Column(name = "customer_type", length = 10)
    public CustomerType customerType;

    @Column(name = "customer_company_name")
    public String customerCompanyName;

    @Enumerated(EnumType.STRING)
    @Column(name = "customer_salutation", length = 10)
    public Salutation customerSalutation;

    @Column(name = "customer_first_name")
    public String customerFirstName;

    @Column(name = "customer_last_name")
    public String customerLastName;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "street", column = @Column(name = "billing_street", length = 512, nullable = true)),
            @AttributeOverride(name = "postalCode", column = @Column(name = "billing_postal_code", nullable = true)),
            @AttributeOverride(name = "city", column = @Column(name = "billing_city", nullable = true)),
            @AttributeOverride(name = "country", column = @Column(name = "billing_country", nullable = true))
    })
    public Address billingAddress;

    // The customer's different delivery address, otherwise a copy of the billing address.
    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "street", column = @Column(name = "shipping_street", length = 512, nullable = true)),
            @AttributeOverride(name = "postalCode", column = @Column(name = "shipping_postal_code", nullable = true)),
            @AttributeOverride(name = "city", column = @Column(name = "shipping_city", nullable = true)),
            @AttributeOverride(name = "country", column = @Column(name = "shipping_country", nullable = true))
    })
    public Address shippingAddress;

    @Enumerated(EnumType.STRING)
    @Column(name = "price_zone", length = 2)
    public PriceZone priceZone;

    // Copies name and addresses of the customer at submission; the zone is set by the caller.
    public void snapshotCustomer(Kunde kunde) {
        customerType = kunde.customerType;
        customerCompanyName = kunde.companyName;
        customerSalutation = kunde.salutation;
        customerFirstName = kunde.firstName;
        customerLastName = kunde.lastName;
        billingAddress = copy(kunde.address);
        shippingAddress = copy(kunde.effectiveDeliveryAddress());
    }

    public String customerDisplayName() {
        return CustomerNames.displayName(customerType, customerCompanyName, customerFirstName, customerLastName);
    }

    // First and last name, for the mail greeting.
    public String customerPersonName() {
        return CustomerNames.join(customerFirstName, customerLastName);
    }

    public String customerContactLine() {
        return CustomerNames.contactLine(customerType, customerSalutation, customerFirstName, customerLastName);
    }

    // Own instance: an embeddable must never be shared between two entities.
    private static Address copy(Address address) {
        return address == null ? null : new Address(address.street, address.postalCode, address.city, address.country);
    }

    // Sets gross/net/tax from the item snapshots (gross, rate and, for new items, net).
    public void applyTotalsFromItems() {
        ArticleTax.Totals totals = ArticleTax.totals(items.stream()
                .map(OrderItem::taxLine)
                .toList());
        orderValue = totals.gross();
        netValue = totals.net();
        taxValue = totals.tax();
    }
}
