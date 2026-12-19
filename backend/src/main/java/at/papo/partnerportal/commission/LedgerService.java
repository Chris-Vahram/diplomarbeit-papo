package at.papo.partnerportal.commission;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.career.CareerService;
import at.papo.partnerportal.category.SpecialistAreaService;
import at.papo.partnerportal.commission.CommissionMovement.Account;
import at.papo.partnerportal.commission.CommissionMovement.Kind;
import at.papo.partnerportal.commission.LedgerDtos.CorrectionRequest;
import at.papo.partnerportal.commission.LedgerDtos.MovementDto;
import at.papo.partnerportal.commission.LedgerDtos.MovementList;
import at.papo.partnerportal.commission.LedgerDtos.PoolDto;
import at.papo.partnerportal.commission.LedgerDtos.PoolRequest;
import at.papo.partnerportal.commission.LedgerDtos.Sums;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.security.CurrentActor;
import at.papo.partnerportal.security.CurrentCompany;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Company corrections, movement views and the bonus pool (commission-ledger and bonus-pool specs,
// design D8). Movements are only ever added, never changed or deleted.
@ApplicationScoped
public class LedgerService {

    static final String REASON_REQUIRED = "Bitte einen Grund angeben.";
    static final ZoneId VIENNA = ZoneId.of("Europe/Vienna");
    private static final BigDecimal MAX = new BigDecimal("9999999999.99");

    @Inject
    CurrentCompany currentCompany;

    @Inject
    CurrentActor currentActor;

    @Inject
    CareerService careerService;

    @Inject
    SpecialistAreaService specialistAreaService;

    @Transactional
    public MovementDto bookCorrection(CorrectionRequest request) {
        CompanyProfile company = currentCompany.resolve();
        String reason = reason(request.reason());
        BigDecimal pp = signed(request.pp());
        BigDecimal qp = signed(request.qp());
        BigDecimal amount = signed(request.amount());
        if (pp.signum() == 0 && qp.signum() == 0 && amount.signum() == 0) {
            throw new ApiException(400, "Bitte mindestens einen Wert angeben.");
        }
        Partner partner = CareerService.lockPartner(company, request.partnerId());
        CommissionMovement reverses = reference(company, request.reversesId());
        CommissionMovement movement = new CommissionMovement();
        movement.company = company;
        movement.account = Account.PARTNER;
        movement.partner = partner;
        movement.kind = Kind.CORRECTION;
        movement.pp = pp;
        movement.qp = qp;
        movement.amount = amount;
        movement.levelName = partner.careerLevel == null ? null : partner.careerLevel.name;
        movement.reason = reason;
        movement.reverses = reverses;
        movement.createdBy = currentActor.name();
        movement.persist();
        // Corrections count towards the level at once (design D7).
        careerService.evaluatePromotion(partner);
        return MovementDto.company(movement);
    }

    public MovementList companyMovements(Long partnerId, LocalDate from, LocalDate to, String kind) {
        CompanyProfile company = currentCompany.resolve();
        Filter filter = new Filter("m.company = :company and m.account = :account");
        filter.param("company", company).param("account", Account.PARTNER);
        if (partnerId != null) {
            filter.and("m.partner.id = :partner").param("partner", partnerId);
        }
        filter.period(from, to);
        if (kind != null && !kind.isBlank()) {
            filter.and("m.kind = :kind").param("kind", kind(kind));
        }
        List<CommissionMovement> movements = filter.list();
        return new MovementList(movements.stream().map(MovementDto::company).toList(), Sums.of(movements));
    }

    public MovementList partnerMovements(Partner partner, LocalDate from, LocalDate to) {
        Filter filter = new Filter("m.account = :account and m.partner = :partner");
        filter.param("account", Account.PARTNER).param("partner", partner);
        filter.period(from, to);
        List<CommissionMovement> movements = filter.list();
        return new MovementList(movements.stream().map(MovementDto::partner).toList(), Sums.of(movements));
    }

    public PoolDto pool(String kind) {
        CompanyProfile company = currentCompany.resolve();
        Filter filter = new Filter("m.company = :company and m.account = :account");
        filter.param("company", company).param("account", Account.POOL);
        if (kind != null && !kind.isBlank()) {
            filter.and("m.kind = :kind").param("kind", poolKind(kind));
        }
        List<CommissionMovement> movements = filter.list();
        return new PoolDto(balance(company), movements.stream().map(MovementDto::company).toList(),
                sum(movements, Kind.POOL_IN), sum(movements, Kind.POOL_USE), sum(movements, Kind.CORRECTION));
    }

    // Inflow and use carry a positive amount, the sign comes from the kind; a correction is signed.
    // The company row lock serializes the balance check of concurrent uses.
    @Transactional
    public MovementDto bookPool(PoolRequest request) {
        CompanyProfile company = currentCompany.resolve();
        specialistAreaService.lockCompany(company);
        Kind kind = poolKind(request.kind());
        String reason = reason(request.reason());
        BigDecimal amount = signed(request.amount());
        if (kind != Kind.CORRECTION && amount.signum() <= 0) {
            throw new ApiException(400, "Bitte einen Betrag größer als 0 angeben.");
        }
        if (kind == Kind.CORRECTION && amount.signum() == 0) {
            throw new ApiException(400, "Bitte mindestens einen Wert angeben.");
        }
        if (kind == Kind.POOL_USE) {
            if (amount.compareTo(balance(company)) > 0) {
                throw new ApiException(409, "Der Pool reicht dafür nicht aus.");
            }
            amount = amount.negate();
        }
        CommissionMovement movement = new CommissionMovement();
        movement.company = company;
        movement.account = Account.POOL;
        movement.kind = kind;
        movement.amount = amount;
        movement.reason = reason;
        movement.reverses = reference(company, request.reversesId());
        movement.createdBy = currentActor.name();
        movement.persist();
        return MovementDto.company(movement);
    }

    private static BigDecimal balance(CompanyProfile company) {
        return CommissionMovement.getEntityManager().createQuery("select coalesce(sum(m.amount), 0) "
                        + "from CommissionMovement m where m.company = ?1 and m.account = ?2", BigDecimal.class)
                .setParameter(1, company).setParameter(2, Account.POOL).getSingleResult().setScale(2);
    }

    private static BigDecimal sum(List<CommissionMovement> movements, Kind kind) {
        return movements.stream().filter(m -> m.kind == kind).map(m -> m.amount)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    private static CommissionMovement reference(CompanyProfile company, Long id) {
        if (id == null) {
            return null;
        }
        CommissionMovement movement = CommissionMovement.find("id = ?1 and company = ?2", id, company).firstResult();
        if (movement == null) {
            throw new ApiException(404, "Buchung nicht gefunden.");
        }
        return movement;
    }

    private static String reason(String value) {
        String reason = value == null ? "" : value.strip();
        if (reason.length() < 3 || reason.length() > 500) {
            throw new ApiException(400, REASON_REQUIRED);
        }
        return reason;
    }

    private static BigDecimal signed(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2);
        }
        if (value.stripTrailingZeros().scale() > 2 || value.abs().compareTo(MAX) > 0) {
            throw new ApiException(400, "Bitte Werte mit höchstens zwei Nachkommastellen angeben.");
        }
        return value.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static Kind kind(String value) {
        try {
            Kind kind = Kind.valueOf(value);
            if (kind == Kind.SALE || kind == Kind.CORRECTION) {
                return kind;
            }
        } catch (IllegalArgumentException ignored) {
            // falls through
        }
        throw new ApiException(400, "Unbekannte Buchungsart.");
    }

    private static Kind poolKind(String value) {
        if ("POOL_IN".equals(value)) return Kind.POOL_IN;
        if ("POOL_USE".equals(value)) return Kind.POOL_USE;
        if ("CORRECTION".equals(value)) return Kind.CORRECTION;
        throw new ApiException(400, "Unbekannte Buchungsart.");
    }

    // Small JPQL builder for the optional filters; periods are calendar days in Vienna, inclusive.
    private static final class Filter {
        private final StringBuilder where;
        private final Map<String, Object> params = new HashMap<>();

        Filter(String base) {
            where = new StringBuilder(base);
        }

        Filter and(String clause) {
            where.append(" and ").append(clause);
            return this;
        }

        Filter param(String name, Object value) {
            params.put(name, value);
            return this;
        }

        void period(LocalDate from, LocalDate to) {
            if (from != null) {
                and("m.createdAt >= :from").param("from", from.atStartOfDay(VIENNA).toInstant());
            }
            if (to != null) {
                and("m.createdAt < :to").param("to", to.plusDays(1).atStartOfDay(VIENNA).toInstant());
            }
        }

        List<CommissionMovement> list() {
            var query = CommissionMovement.getEntityManager().createQuery("select m from CommissionMovement m "
                    + "left join fetch m.partner left join fetch m.order left join fetch m.reverses where " + where
                    + " order by m.createdAt desc, m.id desc", CommissionMovement.class);
            params.forEach(query::setParameter);
            return new ArrayList<>(query.getResultList());
        }
    }
}
