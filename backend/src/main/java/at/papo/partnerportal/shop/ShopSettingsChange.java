package at.papo.partnerportal.shop;

import at.papo.partnerportal.business.CompanyProfile;
import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

// Every save of the shop settings with actor and time (shop-settings spec); append-only.
@Entity
@Table(name = "shop_settings_change")
public class ShopSettingsChange extends PanacheEntity {

    @ManyToOne(optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    public CompanyProfile company;

    @Column(nullable = false)
    public long revision;

    @Column(nullable = false)
    public Instant changedAt;

    @Column(nullable = false, length = 255)
    public String changedBy;

    // The saved settings as JSON (ShopSettingsDto without audit fields).
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    public String content;
}
