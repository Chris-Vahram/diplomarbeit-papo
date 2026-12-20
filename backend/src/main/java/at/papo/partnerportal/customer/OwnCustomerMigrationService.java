package at.papo.partnerportal.customer;

import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.order.OrderPurpose;
import at.papo.partnerportal.partner.Partner;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import java.util.Arrays;
import java.util.stream.Collectors;

// Startup migration of partner-internal-order (Migration Plan 2): existing orders are customer
// orders, every partner gets its synced own customer once. Idempotent: the null filter and sync
// (which updates an existing own customer) are no-ops on a second run. The partial unique index
// guards "exactly one own customer per partner" against concurrent writers.
// Hibernate guards the enum column kunde.origin with a CHECK constraint; schema strategy "update"
// never widens it, so on a database from an older version SELF is rejected. The constraint is
// rebuilt from the enum first (as in InstructionStatusMigrationService).
@ApplicationScoped
public class OwnCustomerMigrationService {

    static final String ORIGIN_CONSTRAINT = "kunde_origin_check";

    @Inject
    EntityManager entityManager;

    @Inject
    OwnCustomerService ownCustomerService;

    @Transactional
    public void migrate() {
        entityManager.createNativeQuery("LOCK TABLE partner, kunde IN SHARE ROW EXCLUSIVE MODE").executeUpdate();
        String origins = Arrays.stream(KundeOrigin.values())
                .map(origin -> "'" + origin.name() + "'")
                .collect(Collectors.joining(", "));
        entityManager.createNativeQuery("ALTER TABLE kunde DROP CONSTRAINT IF EXISTS " + ORIGIN_CONSTRAINT)
                .executeUpdate();
        entityManager.createNativeQuery("ALTER TABLE kunde ADD CONSTRAINT " + ORIGIN_CONSTRAINT
                + " CHECK (origin IN (" + origins + "))").executeUpdate();
        Order.update("purpose = ?1 where purpose is null", OrderPurpose.CUSTOMER);
        for (Partner partner : Partner.<Partner>listAll()) {
            ownCustomerService.sync(partner);
        }
        entityManager.flush();
        entityManager.createNativeQuery("CREATE UNIQUE INDEX IF NOT EXISTS uk_kunde_own_customer "
                + "ON kunde (ownerpartner_id) WHERE origin = 'SELF'").executeUpdate();
    }
}
