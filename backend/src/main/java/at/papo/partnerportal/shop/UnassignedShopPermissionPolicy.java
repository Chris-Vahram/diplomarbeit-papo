package at.papo.partnerportal.shop;

import io.quarkus.arc.DefaultBean;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.Optional;

// Interim policy until the permission matrix exists: no entry belongs to a point, so every
// change of a released shop is reviewed (the safe state, add-shop-change-review Decision 3).
@ApplicationScoped
@DefaultBean
public class UnassignedShopPermissionPolicy implements ShopPermissionPolicy {

    @Override
    public Optional<Mode> mode(PartnerShop shop, ShopDiff.Entry entry) {
        return Optional.empty();
    }
}
