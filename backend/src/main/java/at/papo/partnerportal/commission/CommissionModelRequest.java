package at.papo.partnerportal.commission;

// active is ignored on create (new models start active).
public record CommissionModelRequest(String code, String name, Boolean active) {
}
