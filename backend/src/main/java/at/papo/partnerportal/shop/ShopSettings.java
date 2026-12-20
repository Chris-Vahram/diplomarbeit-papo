package at.papo.partnerportal.shop;

import at.papo.partnerportal.business.CompanyProfile;
import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

// "Shop-Einstellungen" of one company, valid for all its partner shops (shop-settings spec,
// add-shop-change-review Decision 6). A company without row uses the defaults below.
@Entity
@Table(name = "shop_settings")
public class ShopSettings extends PanacheEntity {

    static final int DEFAULT_REMINDER_AFTER = 3;

    @OneToOne(optional = false)
    @JoinColumn(name = "company_id", nullable = false, unique = true)
    public CompanyProfile company;

    @Column(nullable = false)
    public boolean reminderEnabled = true;

    // Working days after the first submission (1-20).
    @Column(nullable = false)
    public int reminderAfterDays = DEFAULT_REMINDER_AFTER;

    // Repeat every N working days (1-20); null = remind once.
    public Integer reminderRepeatDays;

    // 0-5 validated addresses, one per line.
    @Column(nullable = false, length = 1300)
    public String reminderRecipients = "";

    // Permission matrix "Anpassungen durch Partner" as {"<POINT>": {"mode", "default"}}
    // (ShopPermissions, endkundenshop-basic-mode Decision 1); null = every point with review.
    @JdbcTypeCode(SqlTypes.JSON)
    public String permissions;

    // Raised on every save; a review compares it with the value at submission.
    @Column(nullable = false)
    public long revision;

    public Instant updatedAt;

    @Column(length = 255)
    public String updatedBy;

    public List<String> recipients() {
        return reminderRecipients.isBlank() ? List.of() : Arrays.asList(reminderRecipients.split("\n"));
    }

    // The saved settings, or unsaved defaults for a company that never saved any.
    public static ShopSettings forCompany(CompanyProfile company) {
        ShopSettings settings = ShopSettings.<ShopSettings>find("company", company).firstResult();
        if (settings == null) {
            settings = new ShopSettings();
            settings.company = company;
        }
        return settings;
    }
}
