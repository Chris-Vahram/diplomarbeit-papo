package at.papo.partnerportal.product;

import java.math.BigDecimal;

// Company view of an article. price = AT gross (derived), netPrice = stored AT net (four decimals).
public record ProductDto(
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
        BigDecimal netPriceDe,
        BigDecimal taxRateDe,
        BigDecimal pp,
        BigDecimal qp,
        ProductGroup productGroup,
        Long specialistAreaId,
        String specialistAreaCode,
        Boolean qualifiesOwnership,
        Boolean requiresInstruction,
        Long commissionModelId,
        String commissionModelName
) {
    public static ProductDto from(Product product) {
        return new ProductDto(product.id, product.articleNumber, product.name, product.price, product.description,
                product.available, product.articleCategory == null ? null : product.articleCategory.name,
                product.imageUrl, product.articleCategory == null ? null : product.articleCategory.id,
                product.taxRatePercent, product.netPriceAt, product.netPriceDe, product.taxRateDe,
                product.pp, product.qp, product.productGroup,
                product.specialistArea == null ? null : product.specialistArea.id,
                product.specialistArea == null ? null : product.specialistArea.code,
                product.qualifiesOwnership, product.requiresInstruction,
                product.commissionModel == null ? null : product.commissionModel.id,
                product.commissionModel == null ? null : product.commissionModel.name);
    }
}
