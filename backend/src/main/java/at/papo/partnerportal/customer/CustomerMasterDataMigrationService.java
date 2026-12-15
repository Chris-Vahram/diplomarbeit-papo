package at.papo.partnerportal.customer;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

// add-customer-master-data D7, runs on every startup after PartnerMasterDataMigrationService.
// Set-based and idempotent: customers without type become PRIVAT, unambiguous country texts of
// portal customers become AT/DE. Everything else (shop rows, unclear countries, salutation,
// telephone, language, creation date) stays as it is; nothing is invented.
@ApplicationScoped
public class CustomerMasterDataMigrationService {

    @Inject
    EntityManager entityManager;

    // Returns the number of changed rows (0 on a second run).
    @Transactional
    public int migrate() {
        int changed = update("update kunde set customer_type = 'PRIVAT' where customer_type is null");
        changed += country("AT", "'österreich', 'oesterreich', 'austria', 'at'");
        changed += country("DE", "'deutschland', 'germany', 'de'");
        // Entities loaded earlier in this startup transaction must not hold pre-update values.
        entityManager.clear();
        return changed;
    }

    private int country(String code, String names) {
        return update("update kunde set country = '" + code + "' where origin = 'PORTAL'"
                + " and lower(trim(country)) in (" + names + ") and country <> '" + code + "'");
    }

    private int update(String sql) {
        return entityManager.createNativeQuery(sql).executeUpdate();
    }
}
