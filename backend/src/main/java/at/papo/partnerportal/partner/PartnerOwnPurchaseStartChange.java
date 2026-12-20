package at.papo.partnerportal.partner;

import at.papo.partnerportal.business.CompanyProfile;
import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

// Append-only history of the own-purchase PP start value (partner-own-order "PP start value with
// history", BR-27), following PartnerLevelChange.
@Entity
@Table(name = "partner_own_purchase_start_changes", indexes = @Index(name = "ix_own_start_change_partner",
        columnList = "partner_id, changed_at"))
public class PartnerOwnPurchaseStartChange extends PanacheEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false, updatable = false)
    public CompanyProfile company;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "partner_id", nullable = false, updatable = false)
    public Partner partner;

    @Column(name = "previous_pp", nullable = false, precision = 12, scale = 2, updatable = false)
    public BigDecimal previousPp;

    @Column(name = "new_pp", nullable = false, precision = 12, scale = 2, updatable = false)
    public BigDecimal newPp;

    @Column(nullable = false, length = 500, updatable = false)
    public String reason;

    @Column(name = "changed_at", nullable = false, updatable = false)
    public Instant changedAt = Instant.now();

    @Column(name = "changed_by", nullable = false, updatable = false)
    public String changedBy;
}
