package at.papo.partnerportal.shop;

import at.papo.partnerportal.partner.Partner;
import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.DynamicUpdate;

import java.time.Instant;

// One public shop per partner (partner-shop spec), created only by the company's enablement
// (add-shop-enablement). The effective status is computed
// by PartnerShopService, never stored, so partner deactivation or article changes
// take effect without touching this row.
// DynamicUpdate: company actions (release, takedown) and draft saves change different
// columns of this row and must not write back each other's stale values.
@Entity
@DynamicUpdate
@Table(name = "partner_shop")
public class PartnerShop extends PanacheEntity {

    @OneToOne(optional = false)
    @JoinColumn(name = "partner_id", nullable = false, unique = true)
    public Partner partner;

    @Column(nullable = false, unique = true, length = ShopKennung.MAX_LENGTH)
    public String kennung;

    // null = never released by the company.
    public Instant releasedAt;

    @Column(nullable = false)
    public boolean offlineByCompany = false;

    @Column(length = 500)
    public String offlineReason;

    @Column(nullable = false)
    public Instant createdAt;

    // Enablement by the company (add-shop-enablement Decision 1). Enabled = enabledAt set and
    // revokedAt null; rows from before the enablement step get enabledAt only if they were
    // released (ShopEnablementMigrationService), the others count as not enabled.
    public Instant enabledAt;

    @Column(length = 255)
    public String enabledBy;

    // Revoked enablement: shop hidden for the partner and the public, all data kept.
    public Instant revokedAt;

    @Column(length = 255)
    public String revokedBy;

    // First-time setup answered ("Shop einrichten", shop-templates spec); null = not yet.
    public Instant setupAt;

    // Shop-draft version (unify-shop-publication Decision 3): raised by every draft change of
    // any page or the design; publication must name the value the editor last saw.
    // Never written by Hibernate: ShopPageService.touch raises it atomically in SQL.
    @Column(nullable = false, updatable = false, columnDefinition = "bigint default 0 not null")
    public long draftRevision;

    public boolean enabled() {
        return enabledAt != null && revokedAt == null;
    }
}
