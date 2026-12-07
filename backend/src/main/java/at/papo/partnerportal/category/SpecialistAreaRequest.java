package at.papo.partnerportal.category;

// active is ignored on create (new Fachbereiche start active).
public record SpecialistAreaRequest(String code, String name, Boolean active) {
}
