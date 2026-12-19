package at.papo.partnerportal.career;

import at.papo.partnerportal.commission.CommissionModel;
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

// Rate per level x commission model (design D2). A missing row counts as 0 percent. The
// training-bonus rate is stored only; bookings follow with 4C.2.
@Entity
@Table(name = "career_level_rates", uniqueConstraints = @UniqueConstraint(name = "uk_career_level_rate",
        columnNames = { "level_id", "commission_model_id" }))
public class CareerLevelRate extends PanacheEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "level_id", nullable = false)
    public CareerLevel level;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "commission_model_id", nullable = false)
    public CommissionModel commissionModel;

    @Column(name = "sales_percent", nullable = false, precision = 5, scale = 2)
    public BigDecimal salesPercent;

    @Column(name = "training_bonus_percent", nullable = false, precision = 5, scale = 2)
    public BigDecimal trainingBonusPercent;

    // Own-purchase discount (partner-own-order D4); null = follows salesPercent.
    @Column(name = "own_discount_percent", precision = 5, scale = 2)
    public BigDecimal ownDiscountPercent;

    @Column(name = "updated_at", nullable = false)
    public Instant updatedAt = Instant.now();

    @Column(name = "updated_by", nullable = false)
    public String updatedBy;
}
