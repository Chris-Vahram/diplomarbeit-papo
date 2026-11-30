package at.papo.partnerportal.doi;

import at.papo.partnerportal.customer.DoiStatus;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.customer.KundeOrigin;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import java.util.List;

// add-customer-double-opt-in D8/D12. Hibernate update does not relax NOT NULL, so the address
// columns of kunde are relaxed here; portal customers from before the DOI become confirmed legacy
// customers. Idempotent: DROP NOT NULL on a nullable column and the null filter are no-ops.
@ApplicationScoped
public class CustomerDoiMigrationService {

    static final List<String> ADDRESS_COLUMNS = List.of("street", "housenumber", "postalcode", "city", "country");

    @Inject
    EntityManager entityManager;

    @Transactional
    public void migrate() {
        for (String column : ADDRESS_COLUMNS) {
            entityManager.createNativeQuery("ALTER TABLE kunde ALTER COLUMN " + column + " DROP NOT NULL")
                    .executeUpdate();
        }
        Kunde.update("doiStatus = ?1, doiLegacy = true where origin = ?2 and doiStatus is null",
                DoiStatus.BESTAETIGT, KundeOrigin.PORTAL);
    }
}
