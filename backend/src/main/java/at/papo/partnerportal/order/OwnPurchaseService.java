package at.papo.partnerportal.order;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.career.CareerService;
import at.papo.partnerportal.commission.CommissionModel;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.partner.PartnerOwnPurchaseStartChange;
import at.papo.partnerportal.security.CurrentActor;
import at.papo.partnerportal.security.CurrentCompany;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;

// Own-purchase discount (partner-own-order D4/D7): PP start value with history, cumulative
// own-purchase PP and the discount rate of an own-order line.
@ApplicationScoped
public class OwnPurchaseService {

    static final String REASON_REQUIRED = "Bitte einen Grund angeben.";
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);
    private static final BigDecimal MAX = new BigDecimal("9999999999.99");

    @Inject
    CurrentCompany currentCompany;

    @Inject
    CurrentActor currentActor;

    @Inject
    CareerService careerService;

    public record StartChangeRequest(BigDecimal startPp, String reason) {
    }

    public record StartChangeDto(BigDecimal previousPp, BigDecimal newPp, String reason, Instant changedAt,
            String changedBy) {
        static StartChangeDto from(PartnerOwnPurchaseStartChange change) {
            return new StartChangeDto(change.previousPp, change.newPp, change.reason, change.changedAt, change.changedBy);
        }
    }

    // Per active model with threshold: reached or the PP still missing.
    public record ThresholdDto(Long commissionModelId, String code, String name, BigDecimal thresholdPp,
            boolean reached, BigDecimal remainingPp) {
    }

    public record ProgressDto(BigDecimal startPp, BigDecimal cumulativePp, List<ThresholdDto> thresholds) {
    }

    // Company view of one partner: progress plus the start value history (newest first).
    public record CompanyViewDto(ProgressDto progress, List<StartChangeDto> history) {
    }

    // Start value + PP x quantity of all lines of fulfilled own orders, all models together (D7).
    // Assumption A-15: fulfilled instead of paid; withdrawals do not reduce the sum yet.
    public static BigDecimal cumulativePp(Partner partner) {
        BigDecimal ordered = Order.getEntityManager().createQuery("select coalesce(sum(i.ppSnapshot * i.quantity), 0) "
                        + "from OrderItem i where i.order.partner = ?1 and i.order.purpose = ?2 and i.order.status = ?3",
                        BigDecimal.class)
                .setParameter(1, partner).setParameter(2, OrderPurpose.OWN).setParameter(3, OrderStatus.FULFILLED)
                .getSingleResult();
        BigDecimal start = partner.ownPurchaseStartPp == null ? ZERO : partner.ownPurchaseStartPp;
        return start.add(ordered).setScale(2, RoundingMode.HALF_UP);
    }

    // Rates of the partner's current level by model id (D4); evaluated once per order, before the
    // lines are priced, so the order reaching a threshold stays undiscounted (D7).
    public Rates ratesFor(Partner partner) {
        return new Rates(careerService.ownDiscountPercentByModel(partner.careerLevel), cumulativePp(partner));
    }

    public record Rates(Map<Long, BigDecimal> byModel, BigDecimal cumulativePp) {
        // 0 without model, without rate row or below the model's threshold.
        public BigDecimal rateFor(CommissionModel model) {
            if (model == null || belowThreshold(model)) {
                return ZERO;
            }
            return byModel.getOrDefault(model.id, ZERO);
        }

        public boolean belowThreshold(CommissionModel model) {
            return model != null && model.ownDiscountThresholdPp != null
                    && cumulativePp.compareTo(model.ownDiscountThresholdPp) < 0;
        }
    }

    public ProgressDto progress(Partner partner) {
        BigDecimal cumulative = cumulativePp(partner);
        List<ThresholdDto> thresholds = CommissionModel.<CommissionModel>find(
                        "company = ?1 and active = true and ownDiscountThresholdPp is not null order by code",
                        partner.company).list().stream()
                .map(model -> {
                    BigDecimal remaining = model.ownDiscountThresholdPp.subtract(cumulative).max(ZERO);
                    return new ThresholdDto(model.id, model.code, model.name, model.ownDiscountThresholdPp,
                            remaining.signum() == 0, remaining);
                }).toList();
        BigDecimal start = partner.ownPurchaseStartPp == null ? ZERO : partner.ownPurchaseStartPp;
        return new ProgressDto(start, cumulative, thresholds);
    }

    public CompanyViewDto companyView(Long partnerId) {
        Partner partner = Partner.find("id = ?1 and company = ?2", partnerId, currentCompany.resolve()).firstResult();
        if (partner == null) {
            throw new ApiException(404, "Partner nicht gefunden.");
        }
        return new CompanyViewDto(progress(partner), history(partner));
    }

    // BR-27: the company sets the historical start value with a mandatory reason; every change is
    // kept with previous and new value, actor and time. Locks the partner row.
    @Transactional
    public CompanyViewDto setStart(Long partnerId, StartChangeRequest request) {
        CompanyProfile company = currentCompany.resolve();
        String reason = request == null || request.reason() == null ? "" : request.reason().strip();
        if (reason.length() < 3 || reason.length() > 500) {
            throw new ApiException(400, REASON_REQUIRED);
        }
        BigDecimal value = request.startPp();
        if (value == null || value.signum() < 0 || value.stripTrailingZeros().scale() > 2 || value.compareTo(MAX) > 0) {
            throw new ApiException(400, "Bitte einen Startwert ab 0 mit höchstens zwei Nachkommastellen angeben.");
        }
        Partner partner = CareerService.lockPartner(company, partnerId);
        PartnerOwnPurchaseStartChange change = new PartnerOwnPurchaseStartChange();
        change.company = company;
        change.partner = partner;
        change.previousPp = partner.ownPurchaseStartPp == null ? ZERO : partner.ownPurchaseStartPp;
        change.newPp = value.setScale(2, RoundingMode.UNNECESSARY);
        change.reason = reason;
        change.changedBy = currentActor.name();
        change.persist();
        partner.ownPurchaseStartPp = change.newPp;
        return new CompanyViewDto(progress(partner), history(partner));
    }

    private static List<StartChangeDto> history(Partner partner) {
        return PartnerOwnPurchaseStartChange.<PartnerOwnPurchaseStartChange>find(
                        "partner = ?1 order by changedAt desc, id desc", partner)
                .list().stream().map(StartChangeDto::from).toList();
    }
}
