package at.papo.partnerportal.career;

import java.math.BigDecimal;
import java.time.Instant;

public final class CareerDtos {

    private CareerDtos() {
    }

    public record LevelRequest(Integer rank, String name, BigDecimal qpThreshold) {
    }

    public record LevelDto(Long id, int rank, String name, BigDecimal qpThreshold, long partnerCount) {
    }

    // ownDiscountPercent null = the own discount follows the sales rate (partner-own-order D4).
    public record RateRequest(BigDecimal salesPercent, BigDecimal trainingBonusPercent, BigDecimal ownDiscountPercent) {
        public RateRequest(BigDecimal salesPercent, BigDecimal trainingBonusPercent) {
            this(salesPercent, trainingBonusPercent, null);
        }
    }

    // ownDiscountPercent is the stored override (null = follows), effectiveOwnDiscountPercent the
    // rate own orders use.
    public record RateDto(Long levelId, Long commissionModelId, BigDecimal salesPercent,
            BigDecimal trainingBonusPercent, BigDecimal ownDiscountPercent, BigDecimal effectiveOwnDiscountPercent) {
        static RateDto from(CareerLevelRate rate) {
            return new RateDto(rate.level.id, rate.commissionModel.id, rate.salesPercent, rate.trainingBonusPercent,
                    rate.ownDiscountPercent, CareerService.ownDiscountPercent(rate));
        }
    }

    public record LevelChangeRequest(Long levelId, String reason) {
    }

    public record LevelChangeDto(String fromLevelName, String toLevelName, PartnerLevelChange.Cause cause,
            String reason, Instant changedAt, String changedBy) {
        static LevelChangeDto from(PartnerLevelChange change) {
            return new LevelChangeDto(change.fromLevelName, change.toLevelName, change.cause, change.reason,
                    change.changedAt, change.changedBy);
        }
    }

    // Partner view (D9): own level, qualifying QP and the distance to the next level.
    public record PartnerCareerDto(String levelName, int rank, BigDecimal qualifyingQp, String nextLevelName,
            BigDecimal nextLevelQp, BigDecimal missingQp) {
    }
}
