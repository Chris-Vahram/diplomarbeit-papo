package at.papo.partnerportal.product;

import io.quarkus.logging.Log;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import java.util.List;

// extend-article-master D9, runs on every startup after ArticleTaxMigrationService. Idempotent and
// set-based: each statement touches only rows that still need it, so a restart without work does
// not load the catalogue. Fills missing net prices from the stored gross (four decimals keep the
// gross exact), reconciles gross prices edited by an older version after a rollback, and gives
// numberless articles a reserved placeholder number. Order items are not touched.
// PostgreSQL round(numeric, n) rounds half away from zero = HALF_UP for these non-negative values.
@ApplicationScoped
public class ArticleMasterMigrationService {

    @Inject
    EntityManager entityManager;

    @Transactional
    public void migrate() {
        update("update product set net_price_at = round(price * 100 / (100 + taxratepercent), 4)"
                + " where net_price_at is null");
        @SuppressWarnings("unchecked")
        List<Object> reconciled = entityManager.createNativeQuery("update product"
                + " set net_price_at = round(price * 100 / (100 + taxratepercent), 4)"
                + " where round(net_price_at * (100 + taxratepercent) / 100, 2) <> price returning id")
                .getResultList();
        reconciled.forEach(id -> Log.infof(
                "Artikel %s: Bruttopreis wurde außerhalb dieser Version geändert, Nettopreis neu berechnet.", id));
        update("update product set article_number = '" + ArticleNumbers.RESERVED_PREFIX + "' || id,"
                + " article_number_normalized = '" + ArticleNumbers.RESERVED_PREFIX + "' || id"
                + " where article_number is null");
        update("update product set pp = 0 where pp is null");
        update("update product set qp = 0 where qp is null");
        update("update product set product_group = 'E' where product_group is null");
        // Entities loaded earlier in this startup transaction must not hold pre-update values.
        entityManager.clear();
    }

    private void update(String sql) {
        entityManager.createNativeQuery(sql).executeUpdate();
    }
}
