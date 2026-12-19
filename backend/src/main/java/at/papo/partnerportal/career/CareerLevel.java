package at.papo.partnerportal.career;

import at.papo.partnerportal.business.CompanyProfile;
import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.Instant;

// Career level per company (career-levels spec, design D2). Rank 1 is the lowest level and always
// starts at 0 QP; thresholds strictly increase with rank.
@Entity
@Table(name = "career_levels", uniqueConstraints = {
        @UniqueConstraint(name = "uk_career_level_rank", columnNames = { "company_id", "rank" }),
        @UniqueConstraint(name = "uk_career_level_name", columnNames = { "company_id", "normalized_name" }) })
public class CareerLevel extends PanacheEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    public CompanyProfile company;

    @Column(nullable = false)
    public int rank;

    @Column(nullable = false, length = 100)
    public String name;

    @Column(name = "normalized_name", nullable = false, length = 100)
    public String normalizedName;

    @Column(name = "qp_threshold", nullable = false, precision = 12, scale = 2)
    public BigDecimal qpThreshold;

    @Column(name = "updated_at", nullable = false)
    public Instant updatedAt = Instant.now();

    @Column(name = "updated_by", nullable = false)
    public String updatedBy;
}
