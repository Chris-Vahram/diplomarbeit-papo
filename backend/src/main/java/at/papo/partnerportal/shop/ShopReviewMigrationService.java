package at.papo.partnerportal.shop;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import java.util.Arrays;
import java.util.stream.Collectors;

// Startup migration (add-shop-change-review): Hibernate guards shop_snapshot.kind with a CHECK
// constraint listing the allowed values; schema strategy "update" never widens it, so SUBMITTED
// would be rejected on a database created by an older version. Rebuilt from the enum; idempotent
// (as in InstructionStatusMigrationService).
@ApplicationScoped
public class ShopReviewMigrationService {

    static final String CONSTRAINT = "shop_snapshot_kind_check";

    @Inject
    EntityManager entityManager;

    @Transactional
    public void migrate() {
        String values = Arrays.stream(ShopSnapshot.Kind.values())
                .map(kind -> "'" + kind.name() + "'")
                .collect(Collectors.joining(", "));
        entityManager.createNativeQuery("ALTER TABLE shop_snapshot DROP CONSTRAINT IF EXISTS " + CONSTRAINT)
                .executeUpdate();
        entityManager.createNativeQuery("ALTER TABLE shop_snapshot ADD CONSTRAINT " + CONSTRAINT
                + " CHECK (kind IN (" + values + "))").executeUpdate();
    }
}
