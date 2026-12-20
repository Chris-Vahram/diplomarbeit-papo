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
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.OptimisticLock;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

// One page of a partner shop (shop-pages spec) as part of the shop draft: content and all
// metadata are draft values; visitors see the page only as contained in the live ShopSnapshot
// (unify-shop-publication). Blocks are not rows: the draft is one JSON {"blocks": [...]}
// validated by ShopBlockValidator. System pages only reserve their slot and segment.
@Entity
@Table(name = "shop_page", uniqueConstraints = {
        @UniqueConstraint(name = "uk_shop_page_segment", columnNames = { "shop_id", "segment" }),
        @UniqueConstraint(name = "uk_shop_page_slot", columnNames = { "shop_id", "slot" })
})
public class ShopPage extends PanacheEntity {

    public static final int SEGMENT_MAX_LENGTH = 60;
    public static final int MENU_NAME_MAX_LENGTH = 40;
    public static final int SEO_TITLE_MAX_LENGTH = 60;
    public static final int SEO_DESCRIPTION_MAX_LENGTH = 160;

    @ManyToOne(optional = false)
    @JoinColumn(name = "shop_id", nullable = false)
    public PartnerShop shop;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    public ShopPageKind kind;

    // null for free pages; unique per shop otherwise (PostgreSQL allows several nulls).
    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    public ShopPageSlot slot;

    @Column(nullable = false, length = SEGMENT_MAX_LENGTH)
    public String segment;

    @Column(nullable = false, length = MENU_NAME_MAX_LENGTH)
    public String menuName;

    // Navigation order among designable pages. Reordering must not invalidate an open editor.
    @OptimisticLock(excluded = true)
    @Column(nullable = false)
    public int position;

    // Draft flag: online in the next publication.
    @Column(nullable = false)
    public boolean online;

    @JdbcTypeCode(SqlTypes.JSON)
    public String draftContent;

    // Optional SEO fields; only take effect once indexing is enabled for released live shops.
    @Column(length = SEO_TITLE_MAX_LENGTH)
    public String seoTitle;

    @Column(length = SEO_DESCRIPTION_MAX_LENGTH)
    public String seoDescription;

    // Optimistic lock for the shared partner login (add-shop-builder-editor Decision 1). The
    // column default lets schema update add it to existing rows.
    @Version
    @Column(nullable = false, columnDefinition = "bigint default 0 not null")
    public long version;

    @Column(nullable = false)
    public Instant updatedAt;
}
