package at.papo.partnerportal.order;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

// snapshot-order-addresses D5, runs on every startup after CustomerMasterDataMigrationService.
// Orders without price zone have no snapshot yet: they get the current data of their customer
// (not historically exact, documented limit) and zone AT, the only zone before this change.
// price_zone is set in the same statement, so a later customer edit is never copied again.
// Items, totals and commission records stay untouched.
@ApplicationScoped
public class OrderCustomerSnapshotMigrationService {

    @Inject
    EntityManager entityManager;

    // Returns the number of changed orders (0 on a second run).
    @Transactional
    public int migrate() {
        int changed = entityManager.createNativeQuery("""
                update orders o set
                    customer_type = k.customer_type,
                    customer_company_name = k.company_name,
                    customer_salutation = k.salutation,
                    customer_first_name = k.firstname,
                    customer_last_name = k.lastname,
                    billing_street = k.street,
                    billing_postal_code = k.postalcode,
                    billing_city = k.city,
                    billing_country = k.country,
                    shipping_street = case when k.delivery_street is not null then k.delivery_street else k.street end,
                    shipping_postal_code = case when k.delivery_street is not null then k.delivery_postal_code else k.postalcode end,
                    shipping_city = case when k.delivery_street is not null then k.delivery_city else k.city end,
                    shipping_country = case when k.delivery_street is not null then k.delivery_country else k.country end,
                    price_zone = 'AT'
                from kunde k
                where o.kunde_id = k.id and o.price_zone is null
                """).executeUpdate();
        // Entities loaded earlier in this startup transaction must not hold pre-update values.
        entityManager.clear();
        return changed;
    }
}
