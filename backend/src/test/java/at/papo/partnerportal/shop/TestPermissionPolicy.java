package at.papo.partnerportal.shop;

import jakarta.enterprise.context.ApplicationScoped;

import java.util.Optional;
import java.util.Set;

// Replaces the interim policy in tests (DefaultBean): by default no entry belongs to a point, like
// the interim policy; a test may declare diff fields as freely allowed and must reset afterwards.
@ApplicationScoped
public class TestPermissionPolicy implements ShopPermissionPolicy {

    static volatile Set<String> freeFields = Set.of();

    @Override
    public Optional<Mode> mode(PartnerShop shop, ShopDiff.Entry entry) {
        return entry.field() != null && freeFields.contains(entry.field()) ? Optional.of(Mode.FREE) : Optional.empty();
    }
}
