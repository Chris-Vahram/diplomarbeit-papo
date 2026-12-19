package at.papo.partnerportal.commission;

import java.math.BigDecimal;

// active is ignored on create (new models start active). ownDiscountThresholdPp null = the own
// discount applies immediately (partner-own-order D4).
public record CommissionModelRequest(String code, String name, Boolean active, BigDecimal ownDiscountThresholdPp) {
    public CommissionModelRequest(String code, String name, Boolean active) {
        this(code, name, active, null);
    }
}
