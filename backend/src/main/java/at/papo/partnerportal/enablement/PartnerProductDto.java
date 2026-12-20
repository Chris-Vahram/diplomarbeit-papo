package at.papo.partnerportal.enablement;

import at.papo.partnerportal.product.ArticleTax;
import at.papo.partnerportal.product.Product;

import java.math.BigDecimal;

// Partner view of an enabled article (product-management spec "Points and product group per
// article"): PP, QP and the expected rate of the partner's level, but no product group or model. netPrice = stored AT net, price = AT gross;
// zone DE (snapshot-order-addresses D4): stored net and rate, derived gross; all null without DE zone.
public record PartnerProductDto(
        Long id,
        String articleNumber,
        String name,
        BigDecimal price,
        String description,
        boolean available,
        String category,
        String imageUrl,
        Long categoryId,
        BigDecimal taxRatePercent,
        BigDecimal netPrice,
        BigDecimal grossPriceDe,
        BigDecimal netPriceDe,
        BigDecimal taxRateDe,
        BigDecimal pp,
        BigDecimal qp,
        BigDecimal expectedRatePercent,
        // Own-order preview (partner-own-order "Discount shown before submitting"): the discount an
        // own order would get now (0 below a threshold) and the PP still missing to the threshold
        // (null without threshold or once reached). The server recalculates on submit.
        BigDecimal ownDiscountPercent,
        BigDecimal ownDiscountMissingPp
) {
    public static PartnerProductDto from(Product product, BigDecimal rate) {
        return from(product, rate, BigDecimal.ZERO.setScale(2), null);
    }

    // rate: sales percent of the partner's level for the article's model; null counts as 0.
    public static PartnerProductDto from(Product product, BigDecimal rate, BigDecimal ownDiscount, BigDecimal missingPp) {
        return new PartnerProductDto(product.id, product.articleNumber, product.name, product.price,
                product.description, product.available,
                product.articleCategory == null ? null : product.articleCategory.name, product.imageUrl,
                product.articleCategory == null ? null : product.articleCategory.id,
                product.taxRatePercent, product.netPriceAt,
                grossDe(product), product.netPriceDe, product.taxRateDe,
                points(product.pp), points(product.qp), rate == null ? BigDecimal.ZERO.setScale(2) : rate,
                ownDiscount, missingPp);
    }

    private static BigDecimal points(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2) : value;
    }

    static BigDecimal grossDe(Product product) {
        return product.netPriceDe == null ? null : ArticleTax.grossFromNet(product.netPriceDe, product.taxRateDe);
    }
}
