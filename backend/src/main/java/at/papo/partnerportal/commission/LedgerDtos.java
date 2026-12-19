package at.papo.partnerportal.commission;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class LedgerDtos {

    private LedgerDtos() {
    }

    public record CorrectionRequest(Long partnerId, BigDecimal pp, BigDecimal qp, BigDecimal amount, String reason,
            Long reversesId) {
    }

    // kind: POOL_IN, POOL_USE or CORRECTION.
    public record PoolRequest(String kind, BigDecimal amount, String reason, Long reversesId) {
    }

    // createdBy is null in partner responses (commission-ledger spec "Movement views").
    public record MovementDto(Long id, Instant createdAt, Long partnerId, String partnerName, Long orderId,
            CommissionMovement.Kind kind, BigDecimal pp, BigDecimal qp, BigDecimal ratePercent, BigDecimal amount,
            String levelName, String modelCode, CommissionMovement.Status status, String reason, Long reversesId,
            String createdBy) {

        static MovementDto company(CommissionMovement m) {
            return new MovementDto(m.id, m.createdAt, m.partner == null ? null : m.partner.id,
                    m.partner == null ? null : m.partner.displayName(), m.order == null ? null : m.order.id, m.kind,
                    m.pp, m.qp, m.ratePercent, m.amount, m.levelName, m.modelCode, m.status, m.reason,
                    m.reverses == null ? null : m.reverses.id, m.createdBy);
        }

        static MovementDto partner(CommissionMovement m) {
            return new MovementDto(m.id, m.createdAt, null, null, m.order == null ? null : m.order.id, m.kind,
                    m.pp, m.qp, m.ratePercent, m.amount, m.levelName, m.modelCode, m.status, m.reason,
                    m.reverses == null ? null : m.reverses.id, null);
        }
    }

    public record Sums(BigDecimal pp, BigDecimal qp, BigDecimal amount) {
        static Sums of(List<CommissionMovement> movements) {
            BigDecimal pp = BigDecimal.ZERO.setScale(2);
            BigDecimal qp = BigDecimal.ZERO.setScale(2);
            BigDecimal amount = BigDecimal.ZERO.setScale(2);
            for (CommissionMovement m : movements) {
                pp = pp.add(m.pp);
                qp = qp.add(m.qp);
                amount = amount.add(m.amount);
            }
            return new Sums(pp, qp, amount);
        }
    }

    public record MovementList(List<MovementDto> movements, Sums sums) {
    }

    // Pool view (bonus-pool spec): balance over all bookings, history and sums by kind of the filter.
    public record PoolDto(BigDecimal balance, List<MovementDto> movements, BigDecimal inflows, BigDecimal uses,
            BigDecimal corrections) {
    }
}
