package at.papo.partnerportal.shop;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

// unify-shop-publication Migration Plan: Hibernate update keeps the per-page published
// columns (shop_theme.publishedTheme is NOT NULL, so new shops could not be created), and a
// first live state built from the old drafts would make unpublished changes public. While a
// legacy column exists, every shop's pages, design and snapshots are therefore reset (demo
// data only, confirmed 20.12.2026); ShopPageBootstrap then recreates the defaults. Shops,
// releases, images, inquiries and statistics stay. Runs once: afterwards the columns are gone.
@ApplicationScoped
public class ShopPublicationMigrationService {

    @Inject
    EntityManager entityManager;

    // Returns whether the reset ran.
    @Transactional
    public boolean resetLegacyShops() {
        Number legacy = (Number) entityManager.createNativeQuery("""
                select count(*) from information_schema.columns
                where table_schema = current_schema()
                  and ((table_name = 'shop_theme' and column_name in ('publishedtheme', 'previouspublishedtheme'))
                    or (table_name = 'shop_page' and column_name in ('publishedcontent', 'previouspublishedcontent', 'publishedat')))
                """).getSingleResult();
        if (legacy.longValue() == 0) {
            return false;
        }
        entityManager.createNativeQuery("delete from shop_snapshot").executeUpdate();
        entityManager.createNativeQuery("delete from shop_page").executeUpdate();
        entityManager.createNativeQuery("delete from shop_theme").executeUpdate();
        entityManager.createNativeQuery("update partner_shop set draftRevision = 0, setupAt = null").executeUpdate();
        entityManager.createNativeQuery("""
                alter table shop_theme drop column if exists publishedTheme, drop column if exists previousPublishedTheme
                """).executeUpdate();
        entityManager.createNativeQuery("""
                alter table shop_page drop column if exists publishedContent, drop column if exists previousPublishedContent,
                    drop column if exists publishedAt
                """).executeUpdate();
        entityManager.clear();
        return true;
    }
}
