package at.papo.partnerportal.commission;

public record CommissionModelDto(Long id, String code, String name, boolean active) {
    public static CommissionModelDto from(CommissionModel model) {
        return new CommissionModelDto(model.id, model.code, model.name, model.active);
    }
}
