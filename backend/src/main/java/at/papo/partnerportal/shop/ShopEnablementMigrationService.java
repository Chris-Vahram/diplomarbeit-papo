package at.papo.partnerportal.shop;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

// add-shop-enablement Migration Plan: shop rows from before the enablement step were created
// by plain page visits, not by a company decision. Only shops the company released count as
// enabled ("Umstellung"); the others stay not enabled with all their data, and a later
// enablement reuses the record. Idempotent: enabled shops always have enabledAt.
@ApplicationScoped
public class ShopEnablementMigrationService {

    static final String ACTOR = "Umstellung";

    @Inject
    EntityManager entityManager;

    // Returns the number of released legacy shops that were marked as enabled.
    @Transactional
    public int migrate() {
        return entityManager.createQuery("""
                update PartnerShop s set s.enabledAt = s.createdAt, s.enabledBy = :actor
                where s.enabledAt is null and s.releasedAt is not null
                """)
                .setParameter("actor", ACTOR)
                .executeUpdate();
    }
}
