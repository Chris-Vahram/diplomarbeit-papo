package at.papo.partnerportal.commission;

import java.math.BigDecimal;

public record CommissionModelDto(Long id, String code, String name, boolean active, BigDecimal ownDiscountThresholdPp) {
    public static CommissionModelDto from(CommissionModel model) {
        return new CommissionModelDto(model.id, model.code, model.name, model.active, model.ownDiscountThresholdPp);
    }
}
