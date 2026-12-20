package at.papo.partnerportal.commission;

import java.math.BigDecimal;

// Commission of one order as every read path shows it (design D6): the sum of its partner
// movements (provisional, no single percentage) or the legacy record of older orders.
public record OrderCommission(BigDecimal value, BigDecimal percentUsed, boolean provisional) {

    static OrderCommission fromMovements(BigDecimal sum) {
        return new OrderCommission(sum, null, true);
    }

    static OrderCommission fromLegacy(CommissionRecord record) {
        return new OrderCommission(record.commissionValue, record.commissionPercentUsed, false);
    }
}
