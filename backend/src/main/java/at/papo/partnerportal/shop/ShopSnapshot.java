package at.papo.partnerportal.shop;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Optional;

// Immutable state of a whole shop (shop-publication spec, unify-shop-publication Decision 1):
// {"theme": {...}, "pages": [{"pageId", "kind", "slot", "segment", "menuName", "position",
// "online", "seoTitle", "seoDescription", "blocks"}]}. At most one row per shop and kind;
// a row's content is never updated. SUBMITTED: the frozen submission under review
// (add-shop-change-review Decision 1); approval turns it into LIVE.
@Entity
@Table(name = "shop_snapshot", uniqueConstraints =
        @UniqueConstraint(name = "uk_shop_snapshot_kind", columnNames = { "shop_id", "kind" }))
public class ShopSnapshot extends PanacheEntity {

    public enum Kind { LIVE, PREVIOUS, SUBMITTED }

    @ManyToOne(optional = false)
    @JoinColumn(name = "shop_id", nullable = false)
    public PartnerShop shop;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    public Kind kind;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    public String content;

    @Column(nullable = false)
    public Instant createdAt;

    // "partner:<id>" for a publication or submission, "system" for the initial state.
    @Column(nullable = false, length = 100)
    public String createdBy;

    static Optional<ShopSnapshot> of(PartnerShop shop, Kind kind) {
        return ShopSnapshot.<ShopSnapshot>find("shop = ?1 and kind = ?2", shop, kind).firstResultOptional();
    }
}
