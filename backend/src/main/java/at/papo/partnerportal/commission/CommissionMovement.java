package at.papo.partnerportal.commission;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.order.OrderItem;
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

import java.math.BigDecimal;
import java.time.Instant;

// Append-only commission ledger (commission-ledger spec, design D4). No endpoint updates or
// deletes a row; a wrong booking is fixed by a correction that references it. Level name, model
// code and rate are snapshots, so later catalog changes never alter booked values.
@Entity
@Table(name = "commission_movements", indexes = {
        @Index(name = "ix_movement_company_partner", columnList = "company_id, partner_id, created_at"),
        @Index(name = "ix_movement_order", columnList = "order_id") })
public class CommissionMovement extends PanacheEntity {

    public enum Account { PARTNER, POOL }

    // TRAINING_BONUS, RETURN and CANCELLATION follow with later changes.
    public enum Kind { SALE, CORRECTION, POOL_IN, POOL_USE }

    public enum Status { VORLAEUFIG, ABGERECHNET }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false, updatable = false)
    public CompanyProfile company;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, updatable = false)
    public Account account;

    // Set iff account = PARTNER.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", updatable = false)
    public Partner partner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", updatable = false)
    public Order order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_item_id", updatable = false)
    public OrderItem orderItem;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    public Kind kind;

    @Column(nullable = false, precision = 12, scale = 2, updatable = false)
    public BigDecimal pp = BigDecimal.ZERO.setScale(2);

    @Column(nullable = false, precision = 12, scale = 2, updatable = false)
    public BigDecimal qp = BigDecimal.ZERO.setScale(2);

    @Column(name = "rate_percent", precision = 5, scale = 2, updatable = false)
    public BigDecimal ratePercent;

    @Column(nullable = false, precision = 12, scale = 2, updatable = false)
    public BigDecimal amount = BigDecimal.ZERO.setScale(2);

    @Column(name = "level_name", length = 100, updatable = false)
    public String levelName;

    @Column(name = "model_code", length = 30, updatable = false)
    public String modelCode;

    // Only a later settlement change sets ABGERECHNET (B-07).
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    public Status status = Status.VORLAEUFIG;

    @Column(length = 500, updatable = false)
    public String reason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reverses_id", updatable = false)
    public CommissionMovement reverses;

    @Column(name = "created_at", nullable = false, updatable = false)
    public Instant createdAt = Instant.now();

    @Column(name = "created_by", nullable = false, updatable = false)
    public String createdBy;
}
