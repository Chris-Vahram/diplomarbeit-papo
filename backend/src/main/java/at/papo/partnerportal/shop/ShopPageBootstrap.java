package at.papo.partnerportal.shop;

import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

// Shops created before add-shop-page-renderer get their theme and pages on the next start
// (design.md Migration Plan). Idempotent, so every start may run it. Shops reset by the
// unify-shop-publication migration get their defaults and first live state here as well.
@ApplicationScoped
public class ShopPageBootstrap {

    @Inject
    ShopPageService pageService;

    @Inject
    ShopPublicationMigrationService publicationMigration;

    @Transactional
    void onStart(@Observes StartupEvent event) {
        publicationMigration.resetLegacyShops();
        PartnerShop.<PartnerShop>listAll().forEach(pageService::ensureDefaults);
    }
}
