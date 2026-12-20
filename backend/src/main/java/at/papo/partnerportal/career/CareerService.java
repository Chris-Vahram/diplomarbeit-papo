package at.papo.partnerportal.career;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.career.CareerDtos.LevelDto;
import at.papo.partnerportal.career.CareerDtos.LevelRequest;
import at.papo.partnerportal.career.CareerDtos.RateDto;
import at.papo.partnerportal.career.CareerDtos.RateRequest;
import at.papo.partnerportal.category.SpecialistAreaService;
import at.papo.partnerportal.commission.CommissionModel;
import at.papo.partnerportal.commission.CommissionModelService;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.security.CurrentActor;
import at.papo.partnerportal.security.CurrentCompany;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

// Company management of career levels and rates (career-levels spec, design D2/D3). Every write
// takes the company row lock first, like the other company catalogs.
@ApplicationScoped
public class CareerService {

    public static final String NOT_FOUND = "Karrierestufe nicht gefunden.";
    static final String LOWEST_AT_ZERO = "Die niedrigste Stufe beginnt immer bei 0 QP.";
    static final String NOT_INCREASING = "Die QP-Grenze muss höher sein als bei der Stufe darunter.";
    static final String RATE_RANGE = "Der Satz muss zwischen 0 und 100 % liegen.";
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    @Inject
    CurrentCompany currentCompany;

    @Inject
    CurrentActor currentActor;

    @Inject
    SpecialistAreaService specialistAreaService;

    @Inject
    CommissionModelService commissionModelService;

    public List<LevelDto> listLevels() {
        CompanyProfile company = currentCompany.resolve();
        Map<Long, Long> counts = Partner.getEntityManager().createQuery("select p.careerLevel.id, count(p) "
                        + "from Partner p where p.company = ?1 and p.careerLevel is not null group by p.careerLevel.id",
                        Object[].class).setParameter(1, company).getResultList().stream()
                .collect(Collectors.toMap(row -> (Long) row[0], row -> (Long) row[1]));
        return levels(company).stream().map(level -> new LevelDto(level.id, level.rank, level.name,
                level.qpThreshold, counts.getOrDefault(level.id, 0L))).toList();
    }

    @Transactional
    public LevelDto create(LevelRequest request) {
        CompanyProfile company = currentCompany.resolve();
        specialistAreaService.lockCompany(company);
        if (request.rank() == null || request.rank() < 1 || request.rank() > 999) {
            throw new ApiException(400, "Rang: eine ganze Zahl von 1 bis 999.");
        }
        if (CareerLevel.count("company = ?1 and rank = ?2", company, request.rank()) > 0) {
            throw new ApiException(409, "Diesen Rang gibt es schon.");
        }
        CareerLevel level = new CareerLevel();
        level.company = company;
        level.rank = request.rank();
        apply(level, request, company);
        level.persist();
        checkOrder(company);
        return new LevelDto(level.id, level.rank, level.name, level.qpThreshold, 0);
    }

    // The rank is fixed after creation; name and threshold may change.
    @Transactional
    public LevelDto update(Long id, LevelRequest request) {
        CompanyProfile company = currentCompany.resolve();
        specialistAreaService.lockCompany(company);
        CareerLevel level = findOwn(company, id);
        apply(level, request, company);
        checkOrder(company);
        return new LevelDto(level.id, level.rank, level.name, level.qpThreshold,
                Partner.count("careerLevel", level));
    }

    @Transactional
    public void delete(Long id) {
        CompanyProfile company = currentCompany.resolve();
        specialistAreaService.lockCompany(company);
        CareerLevel level = findOwn(company, id);
        if (level.rank == lowest(company).rank) {
            throw new ApiException(409, "Die niedrigste Stufe kann nicht gelöscht werden.");
        }
        if (Partner.count("careerLevel", level) > 0) {
            throw new ApiException(409, "Diese Stufe ist noch Partnern zugeordnet.");
        }
        CareerLevelRate.delete("level", level);
        level.delete();
    }

    public List<RateDto> listRates() {
        return CareerLevelRate.<CareerLevelRate>find("level.company = ?1", currentCompany.resolve())
                .list().stream().map(RateDto::from).toList();
    }

    @Transactional
    public RateDto setRate(Long levelId, Long modelId, RateRequest request) {
        CompanyProfile company = currentCompany.resolve();
        specialistAreaService.lockCompany(company);
        CareerLevel level = findOwn(company, levelId);
        CommissionModel model = commissionModelService.findOwn(company, modelId);
        BigDecimal sales = percent(request.salesPercent());
        BigDecimal bonus = percent(request.trainingBonusPercent());
        BigDecimal ownDiscount = request.ownDiscountPercent() == null ? null : percent(request.ownDiscountPercent());
        CareerLevelRate rate = CareerLevelRate.find("level = ?1 and commissionModel = ?2", level, model).firstResult();
        if (rate == null) {
            rate = new CareerLevelRate();
            rate.level = level;
            rate.commissionModel = model;
        }
        rate.salesPercent = sales;
        rate.trainingBonusPercent = bonus;
        rate.ownDiscountPercent = ownDiscount;
        rate.updatedAt = Instant.now();
        rate.updatedBy = currentActor.name();
        rate.persist();
        return RateDto.from(rate);
    }

    // Manual level change by the company with a mandatory reason (career-levels spec); any level,
    // also lower ones. The partner row is locked like in the other partner writes.
    @Transactional
    public CareerDtos.LevelChangeDto changeManually(Long partnerId, CareerDtos.LevelChangeRequest request) {
        CompanyProfile company = currentCompany.resolve();
        String reason = request.reason() == null ? "" : request.reason().strip();
        if (reason.length() < 3 || reason.length() > 500) {
            throw new ApiException(400, "Bitte einen Grund angeben.");
        }
        Partner partner = lockPartner(company, partnerId);
        CareerLevel target = findOwn(company, request.levelId());
        if (partner.careerLevel != null && partner.careerLevel.id.equals(target.id)) {
            throw new ApiException(409, "Der Partner hat diese Stufe bereits.");
        }
        return CareerDtos.LevelChangeDto.from(
                record(partner, target, PartnerLevelChange.Cause.MANUAL, reason, currentActor.name()));
    }

    public List<CareerDtos.LevelChangeDto> history(Long partnerId) {
        Partner partner = Partner.find("id = ?1 and company = ?2", partnerId, currentCompany.resolve()).firstResult();
        if (partner == null) {
            throw new ApiException(404, "Partner nicht gefunden.");
        }
        return PartnerLevelChange.<PartnerLevelChange>find("partner = ?1 order by changedAt desc, id desc", partner)
                .list().stream().map(CareerDtos.LevelChangeDto::from).toList();
    }

    // Automatic promotion (career-levels spec, design D7; assumptions A-14 K1-K3): QP of the
    // partner's movements of fulfilled orders plus those without order (corrections), summed over
    // all time. Moves up to the highest reached level, never down. After a manual change only
    // thresholds above the QP of that change count, so a manual demotion holds until the partner
    // earns past the next threshold again. Locks the partner row.
    @Transactional
    public void evaluatePromotion(Partner partner) {
        Partner locked = lockPartner(partner.company, partner.id);
        BigDecimal qp = qualifyingQp(locked);
        int currentRank = locked.careerLevel == null ? 0 : locked.careerLevel.rank;
        PartnerLevelChange lastManual = PartnerLevelChange.<PartnerLevelChange>find(
                "partner = ?1 and cause = ?2 order by changedAt desc, id desc", locked,
                PartnerLevelChange.Cause.MANUAL).firstResult();
        BigDecimal floor = lastManual == null ? null : lastManual.qualifyingQp;
        CareerLevel target = null;
        for (CareerLevel level : levels(locked.company)) {
            if (level.rank > currentRank && level.qpThreshold.compareTo(qp) <= 0
                    && (floor == null || level.qpThreshold.compareTo(floor) > 0)) {
                target = level;
            }
        }
        if (target != null) {
            record(locked, target, PartnerLevelChange.Cause.AUTO, null, "system");
        }
    }

    public static BigDecimal qualifyingQp(Partner partner) {
        return Partner.getEntityManager().createQuery("select coalesce(sum(m.qp), 0) from CommissionMovement m "
                        + "left join m.order o where m.account = ?1 and m.partner = ?2 "
                        + "and (o is null or o.status = ?3)", BigDecimal.class)
                .setParameter(1, at.papo.partnerportal.commission.CommissionMovement.Account.PARTNER)
                .setParameter(2, partner)
                .setParameter(3, at.papo.partnerportal.order.OrderStatus.FULFILLED)
                .getSingleResult().setScale(2);
    }

    // Partner view (D9): own level, qualifying QP, next level and the QP still missing.
    public CareerDtos.PartnerCareerDto partnerView(Partner partner) {
        BigDecimal qp = qualifyingQp(partner);
        CareerLevel current = partner.careerLevel;
        int rank = current == null ? 0 : current.rank;
        CareerLevel next = levels(partner.company).stream().filter(level -> level.rank > rank).findFirst().orElse(null);
        return new CareerDtos.PartnerCareerDto(current == null ? null : current.name, rank, qp,
                next == null ? null : next.name, next == null ? null : next.qpThreshold,
                next == null ? null : next.qpThreshold.subtract(qp).max(BigDecimal.ZERO.setScale(2)));
    }

    // Sets the level and stores the history entry; the caller holds the partner row lock.
    public static PartnerLevelChange record(Partner partner, CareerLevel target, PartnerLevelChange.Cause cause,
            String reason, String actor) {
        PartnerLevelChange change = new PartnerLevelChange();
        change.company = partner.company;
        change.partner = partner;
        if (partner.careerLevel != null) {
            change.fromLevelName = partner.careerLevel.name;
            change.fromRank = partner.careerLevel.rank;
        }
        change.toLevelName = target.name;
        change.toRank = target.rank;
        change.cause = cause;
        change.reason = reason;
        change.changedBy = actor;
        change.qualifyingQp = partner.id == null ? BigDecimal.ZERO.setScale(2) : qualifyingQp(partner);
        change.persist();
        partner.careerLevel = target;
        return change;
    }

    public static Partner lockPartner(CompanyProfile company, Long partnerId) {
        Partner partner = Partner.find("id = ?1 and company = ?2", partnerId, company)
                .withLock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE).firstResult();
        if (partner == null) {
            throw new ApiException(404, "Partner nicht gefunden.");
        }
        return partner;
    }

    // Sales rate of a level for a model; 0 without model or without rate row (D2).
    public BigDecimal salesPercent(CareerLevel level, CommissionModel model) {
        if (level == null || model == null) {
            return BigDecimal.ZERO.setScale(2);
        }
        CareerLevelRate rate = CareerLevelRate.find("level = ?1 and commissionModel = ?2", level, model).firstResult();
        return rate == null ? BigDecimal.ZERO.setScale(2) : rate.salesPercent;
    }

    // Own-discount rate of a cell (partner-own-order D4): the override, else the sales rate.
    public static BigDecimal ownDiscountPercent(CareerLevelRate rate) {
        if (rate == null) {
            return BigDecimal.ZERO.setScale(2);
        }
        return rate.ownDiscountPercent != null ? rate.ownDiscountPercent : rate.salesPercent;
    }

    // Own-discount rates of one level by model id; a model without row is absent (= 0).
    public Map<Long, BigDecimal> ownDiscountPercentByModel(CareerLevel level) {
        if (level == null) {
            return Map.of();
        }
        return CareerLevelRate.<CareerLevelRate>find("level", level).list().stream()
                .collect(Collectors.toMap(rate -> rate.commissionModel.id, CareerService::ownDiscountPercent));
    }

    // Sales rates of one level by model id, for list views without one query per article.
    public Map<Long, BigDecimal> salesPercentByModel(CareerLevel level) {
        if (level == null) {
            return Map.of();
        }
        return CareerLevelRate.<CareerLevelRate>find("level", level).list().stream()
                .collect(Collectors.toMap(rate -> rate.commissionModel.id, rate -> rate.salesPercent));
    }

    public static List<CareerLevel> levels(CompanyProfile company) {
        return CareerLevel.<CareerLevel>find("company = ?1 order by rank", company).list();
    }

    // Level of new and imported partners (career-levels spec): the company's lowest rank. A company
    // provisioned while the application runs has no level yet; it gets "Stufe 1" at 0 QP here,
    // under the company row lock, like the startup migration would create it.
    public static CareerLevel lowest(CompanyProfile company) {
        CareerLevel level = CareerLevel.find("company = ?1 order by rank", company).firstResult();
        if (level != null) {
            return level;
        }
        var entityManager = CareerLevel.getEntityManager();
        entityManager.lock(entityManager.contains(company) ? company
                : entityManager.find(CompanyProfile.class, company.id), jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        level = CareerLevel.find("company = ?1 order by rank", company).firstResult();
        if (level == null) {
            level = new CareerLevel();
            level.company = company;
            level.rank = 1;
            level.name = "Stufe 1";
            level.normalizedName = "stufe 1";
            level.qpThreshold = BigDecimal.ZERO.setScale(2);
            level.updatedBy = "system";
            level.persist();
        }
        return level;
    }

    // First level of a new or imported partner, with history entry (cause START). The partner
    // must be persisted, since the history references it.
    public static void assignStart(Partner partner, String actor) {
        record(partner, lowest(partner.company), PartnerLevelChange.Cause.START, null, actor);
    }

    public static CareerLevel findOwn(CompanyProfile company, Long id) {
        CareerLevel level = id == null ? null : CareerLevel.find("id = ?1 and company = ?2", id, company).firstResult();
        if (level == null) {
            throw new ApiException(404, NOT_FOUND);
        }
        return level;
    }

    private void apply(CareerLevel level, LevelRequest request, CompanyProfile company) {
        String name = request.name() == null ? "" : request.name().strip();
        if (name.isEmpty() || name.length() > 100) {
            throw new ApiException(400, "Name ist erforderlich (höchstens 100 Zeichen).");
        }
        String normalized = name.toLowerCase(Locale.ROOT);
        if (CareerLevel.count("company = ?1 and normalizedName = ?2 and id <> ?3", company, normalized,
                level.id == null ? -1L : level.id) > 0) {
            throw new ApiException(409, "Dieser Name ist bereits vergeben.");
        }
        BigDecimal threshold = request.qpThreshold();
        if (threshold == null || threshold.signum() < 0 || threshold.scale() > 2
                || threshold.compareTo(new BigDecimal("9999999999.99")) > 0) {
            throw new ApiException(400, "Bitte eine QP-Grenze ab 0 mit höchstens zwei Nachkommastellen angeben.");
        }
        level.name = name;
        level.normalizedName = normalized;
        level.qpThreshold = threshold.setScale(2, RoundingMode.UNNECESSARY);
        level.updatedAt = Instant.now();
        level.updatedBy = currentActor.name();
    }

    // Rank 1 (the lowest) starts at 0 QP, every higher rank needs a strictly higher threshold.
    private static void checkOrder(CompanyProfile company) {
        CareerLevel.flush();
        List<CareerLevel> levels = levels(company);
        if (levels.isEmpty()) {
            return;
        }
        if (levels.get(0).rank != 1 || levels.get(0).qpThreshold.signum() != 0) {
            throw new ApiException(400, LOWEST_AT_ZERO);
        }
        for (int i = 1; i < levels.size(); i++) {
            if (levels.get(i).qpThreshold.compareTo(levels.get(i - 1).qpThreshold) <= 0) {
                throw new ApiException(400, NOT_INCREASING);
            }
        }
    }

    private static BigDecimal percent(BigDecimal value) {
        BigDecimal result = value == null ? BigDecimal.ZERO : value;
        if (result.signum() < 0 || result.compareTo(HUNDRED) > 0 || result.stripTrailingZeros().scale() > 2) {
            throw new ApiException(400, RATE_RANGE);
        }
        return result.setScale(2, RoundingMode.UNNECESSARY);
    }
}
