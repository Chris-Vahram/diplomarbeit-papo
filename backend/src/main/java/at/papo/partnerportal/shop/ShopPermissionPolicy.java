package at.papo.partnerportal.shop;

import java.util.List;
import java.util.Optional;

// Permission point of one diff entry and the company's mode for it (add-shop-change-review
// Decision 3). The matrix itself comes with endkundenshop-basic-mode; until then
// UnassignedShopPermissionPolicy assigns no point, so every change needs review.
public interface ShopPermissionPolicy {

    // COMPANY: only the company sets it; REVIEW: partner may change it with approval; FREE: without.
    enum Mode { COMPANY, REVIEW, FREE }

    // Empty: the entry belongs to no permission point.
    Optional<Mode> mode(PartnerShop shop, ShopDiff.Entry entry);

    // Fail-safe: anything not explicitly free needs review, also an entry without point.
    default boolean requiresReview(PartnerShop shop, List<ShopDiff.Entry> entries) {
        return entries.stream().anyMatch(entry -> mode(shop, entry).orElse(Mode.REVIEW) != Mode.FREE);
    }
}
