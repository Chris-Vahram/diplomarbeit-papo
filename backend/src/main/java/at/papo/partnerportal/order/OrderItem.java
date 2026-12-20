package at.papo.partnerportal.order;

import at.papo.partnerportal.category.SpecialistArea;
import at.papo.partnerportal.product.ArticleTax;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.product.ProductGroup;
import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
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

    // extend-article-master (order-management "Order storage"): AT values at ordering time, kept as
    // history (Pflichtenheft §5.2); totals stay derived from the gross snapshot. Null on older items.
    @Column(name = "unit_net_snapshot", precision = 12, scale = 4)
    public BigDecimal unitNetSnapshot;

    @Column(name = "pp_snapshot", precision = 10, scale = 2)
    public BigDecimal ppSnapshot;

    @Column(name = "qp_snapshot", precision = 10, scale = 2)
    public BigDecimal qpSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "product_group_snapshot", length = 1)
    public ProductGroup productGroupSnapshot;

    // Order-time facts for the commission ledger and the instruction process (design D12): the
    // article's commission model code, Fachbereich and "Einschulung erforderlich" (null = open).
    // Lines created before this change keep null; nothing is derived from today's catalog.
    @Column(name = "commission_model_code", length = 30)
    public String commissionModelCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "specialist_area_id")
    public SpecialistArea specialistArea;

    @Column(name = "requires_instruction_snapshot")
    public Boolean requiresInstructionSnapshot;

    // Own orders only (partner-own-order D6): applied own-discount rate and the net unit price
    // before the discount; unitNetSnapshot/unitPriceSnapshot then hold the discounted price. Null on
    // customer-order lines. A value > 0 marks the line for the instruction process (D9).
    @Column(name = "own_discount_percent", precision = 5, scale = 2)
    public BigDecimal ownDiscountPercent;

    @Column(name = "undiscounted_net_snapshot", precision = 12, scale = 4)
    public BigDecimal undiscountedNetSnapshot;

    // Copies the article's current values of the order's price zone (snapshot-order-addresses D3);
    // the DE gross is derived from the DE net like the AT one. The caller checks that zone DE exists.
    public void snapshot(Product product, PriceZone zone) {
        if (zone == PriceZone.DE) {
            unitNetSnapshot = product.netPriceDe;
            taxRatePercentSnapshot = product.taxRateDe;
            unitPriceSnapshot = ArticleTax.grossFromNet(product.netPriceDe, product.taxRateDe);
        } else {
            unitNetSnapshot = product.netPriceAt;
            taxRatePercentSnapshot = product.taxRatePercent;
            unitPriceSnapshot = product.price;
        }
        ppSnapshot = product.pp;
        qpSnapshot = product.qp;
        productGroupSnapshot = product.productGroup;
        commissionModelCode = product.commissionModel == null ? null : product.commissionModel.code;
        specialistArea = product.specialistArea;
        requiresInstructionSnapshot = product.requiresInstruction;
    }

    // Own-order line (partner-own-order D6): keeps the undiscounted net, stores the discounted net
    // (half up, four decimals) as the effective price and derives gross from it with the line's rate.
    public void applyOwnDiscount(BigDecimal ratePercent) {
        ownDiscountPercent = ratePercent;
        undiscountedNetSnapshot = unitNetSnapshot;
        BigDecimal factor = BigDecimal.valueOf(100).subtract(ratePercent);
        unitNetSnapshot = unitNetSnapshot.multiply(factor)
                .divide(BigDecimal.valueOf(100), ArticleTax.NET_SCALE, java.math.RoundingMode.HALF_UP);
        unitPriceSnapshot = ArticleTax.grossFromNet(unitNetSnapshot, taxRatePercentSnapshot);
    }

    public ArticleTax.Line taxLine() {
        return new ArticleTax.Line(unitPriceSnapshot, quantity, taxRatePercentSnapshot);
    }
}
