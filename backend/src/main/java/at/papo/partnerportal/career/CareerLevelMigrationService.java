package at.papo.partnerportal.career;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.partner.Partner;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import java.math.BigDecimal;
import java.util.List;

// Startup migration (add-career-levels-and-commission-ledger, Migration Plan): every company without
// levels gets rank 1 "Stufe 1" at 0 QP, every partner without level gets the lowest level of its
// company with cause MIGRATION. Idempotent; creates no rates on purpose (no invented values).
@ApplicationScoped
public class CareerLevelMigrationService {

    static final String SYSTEM = "system";

    @Inject
    EntityManager entityManager;

    @Transactional
    public void migrate() {
        entityManager.createNativeQuery("LOCK TABLE career_levels, partner IN SHARE ROW EXCLUSIVE MODE")
                .executeUpdate();
        for (CompanyProfile company : CompanyProfile.<CompanyProfile>listAll()) {
            if (CareerLevel.count("company", company) == 0) {
                CareerLevel level = new CareerLevel();
                level.company = company;
                level.rank = 1;
                level.name = "Stufe 1";
                level.normalizedName = "stufe 1";
                level.qpThreshold = BigDecimal.ZERO.setScale(2);
                level.updatedBy = SYSTEM;
                level.persist();
            }
            List<Partner> partners = Partner.list("company = ?1 and careerLevel is null", company);
            if (partners.isEmpty()) {
                continue;
            }
            CareerLevel lowest = CareerService.lowest(company);
            for (Partner partner : partners) {
                partner.careerLevel = lowest;
                PartnerLevelChange change = new PartnerLevelChange();
                change.company = company;
                change.partner = partner;
                change.toLevelName = lowest.name;
                change.toRank = lowest.rank;
                change.cause = PartnerLevelChange.Cause.MIGRATION;
                change.changedBy = SYSTEM;
                change.persist();
            }
        }
    }
}
