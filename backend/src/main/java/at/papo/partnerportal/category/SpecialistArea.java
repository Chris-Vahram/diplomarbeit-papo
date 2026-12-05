package at.papo.partnerportal.category;

import at.papo.partnerportal.business.CompanyProfile;
import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

// Fachbereich catalog per company (specialist-areas spec, extend-article-master D6); 4C extends it.
@Entity
@Table(name = "specialist_areas", uniqueConstraints = {
        @UniqueConstraint(name = "uk_specialist_area_code", columnNames = { "company_id", "code" }),
        @UniqueConstraint(name = "uk_specialist_area_name", columnNames = { "company_id", "normalized_name" }) })
public class SpecialistArea extends PanacheEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    public CompanyProfile company;

    @Column(nullable = false, length = 10)
    public String code;

    @Column(nullable = false, length = 255)
    public String name;

    @Column(name = "normalized_name", nullable = false, length = 255)
    public String normalizedName;

    @Column(nullable = false)
    public boolean active = true;
}
