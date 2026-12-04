package at.papo.partnerportal.product;

import io.quarkus.logging.Log;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

import java.math.BigDecimal;

// extend-article-master D9, runs on every startup after ArticleTaxMigrationService. Idempotent:
// fills missing net prices from the stored gross (four decimals keep the gross exact), reconciles
// gross prices edited by an older version after a rollback, and gives numberless articles a
// reserved placeholder number. Order items are not touched (legacy lines keep their arithmetic).
@ApplicationScoped
public class ArticleMasterMigrationService {

    @Transactional
    public void migrate() {
        for (Product product : Product.<Product>listAll()) {
            if (product.netPriceAt == null) {
                product.netPriceAt = ArticleTax.netFromGross(product.price, product.taxRatePercent);
            } else if (ArticleTax.grossFromNet(product.netPriceAt, product.taxRatePercent).compareTo(product.price) != 0) {
                product.netPriceAt = ArticleTax.netFromGross(product.price, product.taxRatePercent);
                Log.infof("Artikel %d: Bruttopreis wurde außerhalb dieser Version geändert, Nettopreis neu berechnet.",
                        product.id);
            }
            if (product.articleNumber == null) {
                product.setArticleNumber(ArticleNumbers.placeholder(product.id));
            }
            if (product.pp == null) {
                product.pp = BigDecimal.ZERO.setScale(2);
            }
            if (product.qp == null) {
                product.qp = BigDecimal.ZERO.setScale(2);
            }
            if (product.productGroup == null) {
                product.productGroup = ProductGroup.E;
            }
        }
    }
}
