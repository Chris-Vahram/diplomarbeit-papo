package at.papo.partnerportal.enablement;

import at.papo.partnerportal.product.ArticleTax;
import at.papo.partnerportal.product.Product;

import java.math.BigDecimal;

// Partner view of an enabled article: no PP, QP or product group in this stage (product-management
// spec "Points and product group per article"). netPrice = stored AT net, price = AT gross;
// grossPriceDe = derived DE gross, null without DE zone (snapshot-order-addresses D4).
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
        BigDecimal grossPriceDe
) {
    public static PartnerProductDto from(Product product) {
        return new PartnerProductDto(product.id, product.articleNumber, product.name, product.price,
                product.description, product.available,
                product.articleCategory == null ? null : product.articleCategory.name, product.imageUrl,
                product.articleCategory == null ? null : product.articleCategory.id,
                product.taxRatePercent, product.netPriceAt,
                product.netPriceDe == null ? null : ArticleTax.grossFromNet(product.netPriceDe, product.taxRateDe));
    }
}
