package at.papo.partnerportal.shop;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.List;

// Data of the shop change review (add-shop-change-review).
public final class ShopReviewDtos {

    private ShopReviewDtos() {
    }

    // Answer of "Shop veröffentlichen"/"Zur Prüfung einreichen": result "published" or "submitted".
    public record PublishResult(String result, Long reviewId, ShopPageListDto pages) {
    }

    // Before the action: what the button does and what changes compared to the live shop.
    // result "publish" or "submit"; replacesSubmission: an open submission would be replaced.
    public record PublishPreview(String result, boolean fullReview, boolean replacesSubmission, boolean noChanges,
                                 List<ShopDiff.Entry> changes) {
    }

    // Open submission as the partner and the "Webshop" dialog see it.
    public record Submission(Long id, boolean fullReview, Instant firstSubmittedAt, Instant submittedAt) {
        static Submission of(ShopReviewCycle cycle) {
            return cycle == null ? null
                    : new Submission(cycle.id, cycle.fullReview, cycle.firstSubmittedAt, cycle.lastSubmittedAt);
        }
    }

    // Last rejection, shown until the next submission.
    public record Rejection(String reason, Instant rejectedAt, List<String> changes) {
    }

    // "Shop-Prüfungen" queue entry.
    public record ListItem(Long id, Long partnerId, String partnerName, String kennung, boolean fullReview,
                           Instant firstSubmittedAt, Instant submittedAt, int workingDaysWaiting) {
    }

    // One state to render: the snapshot content plus its navigation.
    public record Side(JsonNode state, PublicNavigationDto navigation) {
    }

    // Review view: before = live shop (null for a full review), after = submission. snapshotId: send
    // back with the decision. legalBlocked: approval is refused until the company's legal texts are
    // complete (production only).
    public record Detail(Long id, Long snapshotId, Long partnerId, String partnerName, String kennung, boolean fullReview,
                         Instant firstSubmittedAt, Instant submittedAt, String submittedBy, int workingDaysWaiting,
                         boolean settingsChanged, boolean legalBlocked, List<ShopDiff.Entry> changes, Side before,
                         Side after, PublicShopDto shop, List<PublicArticleDto> articles,
                         List<PublicCategoryDto> categories) {
    }

    // Audit entry for the "Webshop" dialog.
    public record Event(String type, String actor, Instant createdAt, String reason) {
        static Event of(ShopReviewEvent event) {
            return new Event(event.type.name(), event.actor, event.createdAt, event.reason);
        }
    }
}
