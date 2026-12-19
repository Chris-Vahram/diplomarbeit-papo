package at.papo.partnerportal.career;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.partner.Partner;
import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

// Level history of a partner (career-levels spec). Level names and ranks are snapshots, so a
// later rename or deletion of a level does not alter the history.
@Entity
@Table(name = "partner_level_changes", indexes = @Index(name = "ix_level_change_partner",
        columnList = "partner_id, changed_at"))
public class PartnerLevelChange extends PanacheEntity {

    // START = first level of a newly created or imported partner.
    public enum Cause { AUTO, MANUAL, MIGRATION, START }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false, updatable = false)
    public CompanyProfile company;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "partner_id", nullable = false, updatable = false)
    public Partner partner;

    @Column(name = "from_level_name", length = 100, updatable = false)
    public String fromLevelName;

    @Column(name = "from_rank", updatable = false)
    public Integer fromRank;

    @Column(name = "to_level_name", nullable = false, length = 100, updatable = false)
    public String toLevelName;

    @Column(name = "to_rank", nullable = false, updatable = false)
    public int toRank;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    public Cause cause;

    @Column(length = 500, updatable = false)
    public String reason;

    // Qualifying QP at the time of the change. After a manual change, automatic promotion only
    // counts thresholds above this value, so a manual demotion is not undone by the next booking.
    @Column(name = "qualifying_qp", precision = 12, scale = 2, updatable = false)
    public java.math.BigDecimal qualifyingQp;

    @Column(name = "changed_at", nullable = false, updatable = false)
    public Instant changedAt = Instant.now();

    @Column(name = "changed_by", nullable = false, updatable = false)
    public String changedBy;
}
