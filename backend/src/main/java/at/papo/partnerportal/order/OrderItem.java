package at.papo.partnerportal.order;

import at.papo.partnerportal.product.ArticleTax;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.product.ProductGroup;
import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.ManyToOne;

import java.math.BigDecimal;

@Entity
public class OrderItem extends PanacheEntity {

    @ManyToOne(optional = false)
    public Order order;

    @ManyToOne(optional = false)
    public Product product;

    @Column(nullable = false)
    public int quantity;

    // Product price at the moment of ordering — protects historical order value
    // and commission from later central price changes, see design.md.
    @Column(nullable = false, precision = 10, scale = 2)
    public BigDecimal unitPriceSnapshot;

    // Tax rate at the moment of ordering (article-tax spec); unitPriceSnapshot is gross. Nullable in
    // DDL for Hibernate update on existing rows; ArticleTaxMigrationService backfills 20.
    @Column(precision = 5, scale = 2)
    public BigDecimal taxRatePercentSnapshot;

    // extend-article-master (order-management "Order storage"): AT values at ordering time. Null on
    // items from before this change; those keep the legacy derivation of net from gross.
    @Column(name = "unit_net_snapshot", precision = 12, scale = 4)
    public BigDecimal unitNetSnapshot;

    @Column(name = "pp_snapshot", precision = 10, scale = 2)
    public BigDecimal ppSnapshot;

    @Column(name = "qp_snapshot", precision = 10, scale = 2)
    public BigDecimal qpSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "product_group_snapshot", length = 1)
    public ProductGroup productGroupSnapshot;

    // Copies the article's current AT values (zone AT for every order, design D3).
    public void snapshot(Product product) {
        unitPriceSnapshot = product.price;
        taxRatePercentSnapshot = product.taxRatePercent;
        unitNetSnapshot = product.netPriceAt;
        ppSnapshot = product.pp;
        qpSnapshot = product.qp;
        productGroupSnapshot = product.productGroup;
    }

    public ArticleTax.Line taxLine() {
        return new ArticleTax.Line(unitPriceSnapshot, quantity, taxRatePercentSnapshot, unitNetSnapshot);
    }
}
