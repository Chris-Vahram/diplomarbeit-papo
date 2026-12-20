package at.papo.partnerportal.shop;

import io.quarkus.arc.DefaultBean;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Optional;

// Review requirement from the company's permission matrix (endkundenshop-basic-mode Decision 4):
// each diff entry belongs to one ShopPermissionPoint (ShopPermissionPoint.of) and takes that
// point's mode; an unassigned entry has no mode and therefore needs review.
@ApplicationScoped
@DefaultBean
public class MatrixShopPermissionPolicy implements ShopPermissionPolicy {

    @Inject
    ShopResolver resolver;

    @Override
    public Optional<Mode> mode(PartnerShop shop, ShopDiff.Entry entry) {
        return mode(resolver.permissions(shop.partner.company), entry);
    }

    static Optional<Mode> mode(ShopPermissions permissions, ShopDiff.Entry entry) {
        return ShopPermissionPoint.of(entry).map(permissions::mode);
    }

    // Settings are read once for the whole list.
    @Override
    public boolean requiresReview(PartnerShop shop, List<ShopDiff.Entry> entries) {
        ShopPermissions permissions = resolver.permissions(shop.partner.company);
        return entries.stream().anyMatch(entry -> mode(permissions, entry).orElse(Mode.REVIEW) != Mode.FREE);
    }
}
