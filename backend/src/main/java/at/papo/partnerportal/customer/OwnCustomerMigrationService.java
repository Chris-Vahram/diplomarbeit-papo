package at.papo.partnerportal.customer;

import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.order.OrderPurpose;
import at.papo.partnerportal.partner.Partner;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

// Startup migration of partner-internal-order (Migration Plan 2): existing orders are customer
// orders, every partner gets its synced own customer once. Idempotent: the null filter and sync
// (which updates an existing own customer) are no-ops on a second run. The partial unique index
// guards "exactly one own customer per partner" against concurrent writers.
@ApplicationScoped
public class OwnCustomerMigrationService {

    @Inject
    EntityManager entityManager;

    @Inject
    OwnCustomerService ownCustomerService;

    @Transactional
    public void migrate() {
        entityManager.createNativeQuery("LOCK TABLE partner, kunde IN SHARE ROW EXCLUSIVE MODE").executeUpdate();
        Order.update("purpose = ?1 where purpose is null", OrderPurpose.CUSTOMER);
        for (Partner partner : Partner.<Partner>listAll()) {
            ownCustomerService.sync(partner);
        }
        entityManager.flush();
        entityManager.createNativeQuery("CREATE UNIQUE INDEX IF NOT EXISTS uk_kunde_own_customer "
                + "ON kunde (ownerpartner_id) WHERE origin = 'SELF'").executeUpdate();
    }
}
