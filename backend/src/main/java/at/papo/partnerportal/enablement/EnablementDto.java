package at.papo.partnerportal.enablement;

import at.papo.partnerportal.product.Product;

import java.math.BigDecimal;

public record EnablementDto(
        Long productId,
        String articleNumber,
        String name,
        BigDecimal price,
        String category,
        boolean available,
        boolean enabled,
        BigDecimal taxRatePercent,
        BigDecimal netPrice,
        // Zone DE for the company manual order (snapshot-order-addresses D4); null without DE zone.
        BigDecimal grossPriceDe,
        BigDecimal netPriceDe,
        BigDecimal taxRateDe,
        // Own-order preview for the company manual order (partner-own-order D11), like PartnerProductDto.
        BigDecimal ownDiscountPercent,
        BigDecimal ownDiscountMissingPp
) {
    public static EnablementDto from(Product product, boolean enabled, BigDecimal ownDiscount, BigDecimal missingPp) {
        return new EnablementDto(product.id, product.articleNumber, product.name, product.price,
                product.articleCategory == null ? null : product.articleCategory.name,
                product.available, enabled, product.taxRatePercent, product.netPriceAt,
                PartnerProductDto.grossDe(product), product.netPriceDe, product.taxRateDe, ownDiscount, missingPp);
    }
}
