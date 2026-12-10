package at.papo.partnerportal.partner;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

// extend-partner-master-data D4, runs on every startup. Set-based and idempotent: the old partner
// name stays as company name and becomes the last name until edited; addresses with a separate
// house number get it joined into the one-line street ("-" is the rollback placeholder from
// docs/DEPLOYMENT.md and is dropped, not joined). Rows written by an older version after a
// rollback are picked up the same way on the next start.
@ApplicationScoped
public class PartnerMasterDataMigrationService {

    private static final String[] ADDRESS_TABLES = { "partner", "kunde", "shop_customer_account" };

    @Inject
    EntityManager entityManager;

    @Transactional
    public void migrate() {
        update("alter table partner alter column name drop not null");
        update("update partner set last_name = name where last_name is null and name is not null");
        // The old house-number column exists only in databases created before this change.
        for (String table : ADDRESS_TABLES) {
            // Joined legacy values can exceed 255 characters; widen before joining (no-op afterwards).
            update("alter table " + table + " alter column street type varchar(512)");
            if (!hasColumn(table, "housenumber")) {
                continue;
            }
            update("alter table " + table + " alter column housenumber drop not null");
            update("update " + table + " set street = trim(coalesce(street, '') || ' ' || trim(housenumber)),"
                    + " housenumber = null where housenumber is not null and trim(housenumber) not in ('', '-')");
            update("update " + table + " set housenumber = null where housenumber is not null");
        }
        // Entities loaded earlier in this startup transaction must not hold pre-update values.
        entityManager.clear();
    }

    private boolean hasColumn(String table, String column) {
        return ((Number) entityManager.createNativeQuery("select count(*) from information_schema.columns"
                + " where table_schema = current_schema() and table_name = ?1 and column_name = ?2")
                .setParameter(1, table).setParameter(2, column).getSingleResult()).intValue() > 0;
    }

    private void update(String sql) {
        entityManager.createNativeQuery(sql).executeUpdate();
    }
}
