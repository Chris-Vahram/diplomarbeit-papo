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

    public record RateRequest(BigDecimal salesPercent, BigDecimal trainingBonusPercent) {
    }

    public record RateDto(Long levelId, Long commissionModelId, BigDecimal salesPercent,
            BigDecimal trainingBonusPercent) {
        static RateDto from(CareerLevelRate rate) {
            return new RateDto(rate.level.id, rate.commissionModel.id, rate.salesPercent, rate.trainingBonusPercent);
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
