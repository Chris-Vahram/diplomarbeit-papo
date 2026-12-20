package at.papo.partnerportal.shop;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.Optional;
import java.util.Set;

// Replaces the matrix policy in tests (DefaultBean): by default no entry belongs to a point, so
// every change needs review as the review tests expect; a test may declare diff fields as freely
// allowed, or switch to the real matrix, and must reset afterwards.
@ApplicationScoped
public class TestPermissionPolicy implements ShopPermissionPolicy {

    static volatile Set<String> freeFields = Set.of();
    static volatile boolean matrix;

    @Inject
    ShopResolver resolver;

    @Override
    public Optional<Mode> mode(PartnerShop shop, ShopDiff.Entry entry) {
        if (matrix) {
            return MatrixShopPermissionPolicy.mode(resolver.permissions(shop.partner.company), entry);
        }
        return entry.field() != null && freeFields.contains(entry.field()) ? Optional.of(Mode.FREE) : Optional.empty();
    }
}
