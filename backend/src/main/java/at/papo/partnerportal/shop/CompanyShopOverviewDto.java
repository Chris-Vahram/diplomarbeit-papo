package at.papo.partnerportal.shop;

// pendingReview: open submission, shown as count and marker (add-shop-change-review).
public record CompanyShopOverviewDto(Long partnerId, String kennung, ShopStatus status, boolean pendingReview) {
}
