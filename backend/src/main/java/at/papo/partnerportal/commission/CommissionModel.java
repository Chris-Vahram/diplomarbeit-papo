package at.papo.partnerportal.commission;

import at.papo.partnerportal.business.CompanyProfile;
import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

// Commission model catalog per company (commission-models spec, design D1). "Keines" is no row:
// an article without model earns no commission.
@Entity
@Table(name = "commission_models", uniqueConstraints = @UniqueConstraint(name = "uk_commission_model_code",
        columnNames = { "company_id", "code" }))
public class CommissionModel extends PanacheEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    public CompanyProfile company;

    @Column(nullable = false, length = 30)
    public String code;

    @Column(nullable = false, length = 255)
    public String name;

    @Column(nullable = false)
    public boolean active = true;

    // "Eigenrabatt ab kumulierten PP" (partner-own-order D4); null = discount applies immediately.
    @Column(name = "own_discount_threshold_pp", precision = 12, scale = 2)
    public java.math.BigDecimal ownDiscountThresholdPp;
}
