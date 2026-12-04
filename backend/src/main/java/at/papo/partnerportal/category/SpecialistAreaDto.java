package at.papo.partnerportal.category;

public record SpecialistAreaDto(Long id, String code, String name, boolean active) {
    public static SpecialistAreaDto from(SpecialistArea area) {
        return new SpecialistAreaDto(area.id, area.code, area.name, area.active);
    }
}
