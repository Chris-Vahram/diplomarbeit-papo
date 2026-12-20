package at.papo.partnerportal.product;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.category.Category;
import at.papo.partnerportal.category.SpecialistArea;
import at.papo.partnerportal.commission.CommissionModel;
import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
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
@Table(uniqueConstraints = @UniqueConstraint(name = "uk_product_company_article_number",
        columnNames = { "company_id", "article_number_normalized" }))
public class Product extends PanacheEntity {

    // Owning company (add-company-tenancy). Nullable in DDL so Hibernate update can add it to
    // existing rows; CompanyTenancyMigrationService backfills it and services always set it.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id")
    public CompanyProfile company;


    @Column(nullable = false)
    public String name;

    // Visible BMD article number (extend-article-master D4); normalized = upper-case unique key.
    // Nullable in DDL so Hibernate update can add it; ArticleMasterMigrationService fills it.
    @Column(name = "article_number", length = 30)
    public String articleNumber;

    @Column(name = "article_number_normalized", length = 30)
    public String articleNumberNormalized;

    // AT gross price, always derived from netPriceAt (ArticleTax.grossFromNet); read paths that
    // show or charge gross prices keep using it.
    @Column(nullable = false, precision = 10, scale = 2)
    public BigDecimal price;

    // Net master values with four decimals (D1); DE zone optional, both or neither.
    @Column(name = "net_price_at", precision = 12, scale = 4)
    public BigDecimal netPriceAt;

    @Column(name = "net_price_de", precision = 12, scale = 4)
    public BigDecimal netPriceDe;

    @Column(name = "tax_rate_de", precision = 5, scale = 2)
    public BigDecimal taxRateDe;

    @Column(precision = 10, scale = 2)
    public BigDecimal pp;

    @Column(precision = 10, scale = 2)
    public BigDecimal qp;

    @Enumerated(EnumType.STRING)
    @Column(name = "product_group", length = 1)
    public ProductGroup productGroup;

    // USt rate in percent (article-tax spec): price is gross, net/tax are derived. Nullable in DDL so
    // Hibernate update can add it to existing rows; ArticleTaxMigrationService backfills 20.
    @Column(precision = 5, scale = 2)
    public BigDecimal taxRatePercent = ArticleTax.normalized(ArticleTax.DEFAULT_RATE);

    @Column(length = 2000)
    public String description;

    @Column(nullable = false)
    public boolean available = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "article_category_id")
    public Category articleCategory;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "specialist_area_id")
    public SpecialistArea specialistArea;

    // Commission model of the company catalog (commission-models spec); null = "keines", no commission.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "commission_model_id")
    public CommissionModel commissionModel;

    // Null represents an article the company has not classified yet.
    public Boolean qualifiesOwnership;
    public Boolean requiresInstruction;

    public String imageUrl;

    // Set when imageUrl points at an uploaded/gallery-picked image (see product-images
    // capability); null when imageUrl is an external URL or unset.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "image_id")
    public ProductImage image;

    // Sets the net master value and derives the stored gross price from it (D1).
    public void setNetPriceAt(BigDecimal net, BigDecimal rate) {
        netPriceAt = ArticleTax.normalizedNet(net);
        taxRatePercent = ArticleTax.normalized(rate);
        price = ArticleTax.grossFromNet(netPriceAt, taxRatePercent);
    }

    public void setArticleNumber(String number) {
        articleNumber = number;
        articleNumberNormalized = ArticleNumbers.normalized(number);
    }
}
