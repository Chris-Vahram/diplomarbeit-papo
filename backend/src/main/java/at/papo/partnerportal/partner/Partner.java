package at.papo.partnerportal.partner;

import at.papo.partnerportal.business.BusinessTaxIdentifier;
import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.common.Address;
import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = { "company_id", "partnerNumber" }))
public class Partner extends PanacheEntity {

    // Owning company (add-company-tenancy). Nullable in DDL so Hibernate update can add it to
    // existing rows; CompanyTenancyMigrationService backfills it and services always set it.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id")
    public CompanyProfile company;


    @Column(nullable = false)
    public String partnerNumber;

    // Optional company name on the former "name" column (extend-partner-master-data D1); nullable
    // in the mapping, the NOT NULL constraint is dropped by PartnerMasterDataMigrationService.
    @Column(name = "name")
    public String companyName;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    public Salutation salutation;

    @Column(name = "title_prefix", length = 50)
    public String titlePrefix;

    @Column(name = "first_name")
    public String firstName;

    @Column(name = "last_name")
    public String lastName;

    @Column(name = "title_suffix", length = 50)
    public String titleSuffix;

    @Embedded
    public Address address;

    @Embedded
    public BusinessTaxIdentifier taxIdentifier;

    public String email;

    public String phone;

    @Column(length = 4000)
    public String internalNote;

    // Legacy percentage (replaced by career levels, add-career-levels-and-commission-ledger D11): no
    // longer in API, form, import or export; new partners write 0 so an older image can still start.
    @Column(nullable = false, precision = 5, scale = 2)
    public BigDecimal commissionPercent = BigDecimal.ZERO;

    // Current career level of the own company; nullable in DDL for Hibernate update, filled by
    // CareerLevelMigrationService and set by every create path.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "career_level_id")
    public at.papo.partnerportal.career.CareerLevel careerLevel;

    @Column(nullable = false)
    public boolean active = true;

    // Historical own-purchase PP start value (partner-own-order D4), changed only by the company with
    // a reason; history in PartnerOwnPurchaseStartChange.
    @Column(name = "own_purchase_start_pp", nullable = false, precision = 12, scale = 2,
            columnDefinition = "numeric(12,2) not null default 0")
    public BigDecimal ownPurchaseStartPp = BigDecimal.ZERO.setScale(2);

    // Name shown everywhere (partner-management "Partner display name"): company name if set,
    // otherwise "Titel Vorname Nachname, Titel".
    public String displayName() {
        if (companyName != null && !companyName.isBlank()) {
            return companyName.strip();
        }
        StringBuilder name = new StringBuilder();
        for (String part : new String[] { titlePrefix, firstName, lastName }) {
            if (part != null && !part.isBlank()) {
                name.append(name.isEmpty() ? "" : " ").append(part.strip());
            }
        }
        if (titleSuffix != null && !titleSuffix.isBlank()) {
            name.append(", ").append(titleSuffix.strip());
        }
        return name.toString();
    }
}
