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

import java.time.Instant;

// Review audit log (add-shop-change-review Decision 7): append-only, never updated or deleted.
@Entity
@Table(name = "shop_review_event", indexes = @Index(name = "idx_shop_review_event_shop", columnList = "shop_id"))
public class ShopReviewEvent extends PanacheEntity {

    public enum Type { SUBMITTED, REPLACED, WITHDRAWN, APPROVED, REJECTED, PUBLISHED }

    @ManyToOne(optional = false)
    @JoinColumn(name = "shop_id", nullable = false)
    public PartnerShop shop;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    public Type type;

    @Column(nullable = false, length = 255)
    public String actor;

    @Column(nullable = false)
    public Instant createdAt;

    @Column(length = 500)
    public String reason;

    static void record(PartnerShop shop, Type type, String actor, String reason) {
        ShopReviewEvent event = new ShopReviewEvent();
        event.shop = shop;
        event.type = type;
        event.actor = actor;
        event.createdAt = Instant.now();
        event.reason = reason;
        event.persist();
    }
}
