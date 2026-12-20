package at.papo.partnerportal.shop;

// Effective shop status, checked in this order: enablement (no record or revoked), release, company takedown, legal texts
// (production deployments only), partner active flag, enabled available articles. NOT_RELEASED is
// "In Bearbeitung"; IN_REVIEW: never released or taken offline, with an open (full-review)
// submission (add-shop-change-review). Other statuses show an open submission as a marker.
public enum ShopStatus {
    NOT_ENABLED,
    NOT_RELEASED,
    IN_REVIEW,
    ONLINE,
    OFFLINE_COMPANY,
    OFFLINE_LEGAL,
    OFFLINE_INACTIVE,
    OFFLINE_NO_ARTICLES
}
