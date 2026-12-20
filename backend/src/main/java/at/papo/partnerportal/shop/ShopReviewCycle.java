package at.papo.partnerportal.shop;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

// One review of a shop from its first submission until approval, rejection or withdrawal
// (add-shop-change-review Decision 1). Replacing the submission updates lastSubmittedAt only,
// so the reminder deadline keeps counting from firstSubmittedAt. Open = closedAt null; at most
// one open cycle per shop, always together with the SUBMITTED snapshot.
@Entity
@Table(name = "shop_review_cycle", indexes = @Index(name = "idx_shop_review_cycle_shop", columnList = "shop_id"))
public class ShopReviewCycle extends PanacheEntity {

    public enum Outcome { APPROVED, REJECTED, WITHDRAWN }

    @ManyToOne(optional = false)
    @JoinColumn(name = "shop_id", nullable = false)
    public PartnerShop shop;

    @Column(nullable = false)
    public Instant firstSubmittedAt;

    @Column(nullable = false)
    public Instant lastSubmittedAt;

    // Login name of the last submission.
    @Column(nullable = false, length = 255)
    public String submittedBy;

    // "Vollprüfung": never released, or taken offline by the company.
    @Column(nullable = false)
    public boolean fullReview;

    // ShopSettings.revision at the last submission, for the hint in the review view.
    @Column(nullable = false)
    public long settingsRevisionAtSubmit;

    // Change list of the last submission against the live shop at that time (ShopDiff labels),
    // kept so the partner still sees what was rejected.
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    public String changes;

    // Working day of the last reminder that listed this cycle (Europe/Vienna).
    public LocalDate lastRemindedOn;

    public Instant closedAt;

    @Column(length = 255)
    public String closedBy;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    public Outcome outcome;

    // Rejection reason, shown to the partner.
    @Column(length = 500)
    public String reason;

    public boolean open() {
        return closedAt == null;
    }

    static Optional<ShopReviewCycle> openFor(PartnerShop shop) {
        return ShopReviewCycle.<ShopReviewCycle>find("shop = ?1 and closedAt is null", shop).firstResultOptional();
    }

    // Latest cycle of the shop, open or closed.
    static Optional<ShopReviewCycle> latest(PartnerShop shop) {
        return ShopReviewCycle.<ShopReviewCycle>find("shop = ?1 order by id desc", shop).firstResultOptional();
    }
}
