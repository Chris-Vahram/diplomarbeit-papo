package at.papo.partnerportal.shop;

import java.time.Instant;

// Portal view of a shop (company and owning partner). Not used by the public API.
// publicEnabled = deployment-wide switch; false means even an ONLINE shop is not reachable.
// missingLegalTexts = company legal texts still shown as placeholder; legalGate = this deployment
// is production, so missing texts block release and take the shop offline. draftChanged: the
// partner's shop draft differs from the live shop ("Unveröffentlichte Änderungen").
// enabledAt/By, revokedAt/By: last enablement and revocation by the company (add-shop-enablement);
// for a partner without shop record kennung is the suggestion the company would confirm.
// submission: open review submission (null if none); lastRejection: reason and changes of the last
// rejection until the next submission (add-shop-change-review). The partner gets the view withoutActors().
public record PartnerShopDto(
        String kennung,
        String publicPath,
        ShopStatus status,
        Instant releasedAt,
        String offlineReason,
        boolean publicEnabled,
        int missingLegalTexts,
        boolean legalGate,
        boolean draftChanged,
        Instant enabledAt,
        String enabledBy,
        Instant revokedAt,
        String revokedBy,
        ShopReviewDtos.Submission submission,
        ShopReviewDtos.Rejection lastRejection
) {
    static PartnerShopDto from(PartnerShop shop, ShopStatus status, boolean publicEnabled,
                               int missingLegalTexts, boolean legalGate, boolean draftChanged,
                               ShopReviewDtos.Submission submission, ShopReviewDtos.Rejection lastRejection) {
        return new PartnerShopDto(shop.kennung, "/shop/" + shop.kennung, status, shop.releasedAt,
                shop.offlineByCompany ? shop.offlineReason : null, publicEnabled, missingLegalTexts, legalGate,
                draftChanged, shop.enabledAt, shop.enabledBy, shop.revokedAt, shop.revokedBy, submission, lastRejection);
    }

    // Partner's own view: the company's staff logins are internal and stay out.
    public PartnerShopDto withoutActors() {
        return new PartnerShopDto(kennung, publicPath, status, releasedAt, offlineReason, publicEnabled,
                missingLegalTexts, legalGate, draftChanged, enabledAt, null, revokedAt, null, submission, lastRejection);
    }

    static PartnerShopDto notEnabled(String suggestedKennung, boolean publicEnabled, int missingLegalTexts,
                                     boolean legalGate) {
        return new PartnerShopDto(suggestedKennung, "/shop/" + suggestedKennung, ShopStatus.NOT_ENABLED, null, null,
                publicEnabled, missingLegalTexts, legalGate, false, null, null, null, null, null, null);
    }
}
