package at.papo.partnerportal.shop;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.partner.Partner;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

// Shop change review (shop-change-review spec, add-shop-change-review Decisions 1-4, 7): the
// partner's publish action either goes live directly or becomes a frozen submission; the company
// approves or rejects it. Every step is written to the audit log.
@ApplicationScoped
public class ShopReviewService {

    static final ZoneId ZONE = ZoneId.of("Europe/Vienna");
    static final String ALREADY_SUBMITTED = "Dieser Stand ist bereits eingereicht.";
    static final String NO_SUBMISSION = "Es gibt keine offene Einreichung.";
    static final String NOT_FOUND = "Diese Prüfung wurde nicht gefunden oder ist bereits abgeschlossen.";
    static final String REPLACED = "Die Einreichung wurde inzwischen ersetzt. Bitte neu laden.";
    static final String REASON = "Bitte einen Grund mit 10 bis 500 Zeichen angeben.";

    @Inject
    PartnerShopService shopService;

    @Inject
    ShopPublicationService publicationService;

    @Inject
    ShopPageService pageService;

    @Inject
    ShopEditorService editorService;

    @Inject
    ShopCatalogService catalogService;

    @Inject
    ShopSettingsService settingsService;

    @Inject
    ShopPermissionPolicy policy;

    @Inject
    ShopResolver resolver;

    @Inject
    ObjectMapper objectMapper;

    // Never released, or taken offline by the company: only a full review brings it online.
    static boolean needsFullReview(PartnerShop shop) {
        return shop.releasedAt == null || shop.offlineByCompany;
    }

    static boolean isFull(ShopReviewCycle cycle) {
        return cycle.fullReview || needsFullReview(cycle.shop);
    }

    // ---- Partner ----

    public ShopReviewDtos.PublishPreview preview(Partner partner) {
        PartnerShop shop = shopService.requireEnabled(partner);
        ShopState draft = pageService.draftState(shop);
        List<ShopDiff.Entry> changes = changes(shop, draft);
        boolean full = needsFullReview(shop);
        ShopReviewCycle open = ShopReviewCycle.openFor(shop).orElse(null);
        boolean noChanges = (!full && sameAsLive(shop, draft)) || (open != null && sameAsSubmission(shop, draft));
        boolean direct = open == null && !full && !policy.requiresReview(shop, changes);
        return new ShopReviewDtos.PublishPreview(direct ? "publish" : "submit", full || (open != null && isFull(open)),
                open != null, noChanges, changes);
    }

    // Changes against the live shop as visitors see both (shop-permissions): template sections a
    // locked structure stores on the first save, or partner values hidden by a lock, are no change.
    private List<ShopDiff.Entry> changes(PartnerShop shop, ShopState draft) {
        ShopState live = pageService.snapshot(shop, ShopSnapshot.Kind.LIVE).orElse(null);
        return ShopDiff.compute(live == null ? null : resolver.editorState(shop, live), resolver.editorState(shop, draft));
    }

    // One transaction under the shop row lock: revision check and validation of the whole draft,
    // then direct publication or submission (Decision 4).
    @Transactional
    public ShopReviewDtos.PublishResult publish(Partner partner, Long draftRevision, String actor) {
        PartnerShop shop = publicationService.checkedShop(partner, draftRevision);
        ShopState draft = pageService.draftState(shop);
        List<ShopDiff.Entry> changes = changes(shop, draft);
        boolean full = needsFullReview(shop);
        ShopReviewCycle open = ShopReviewCycle.openFor(shop).orElse(null);
        if (!full && sameAsLive(shop, draft)) {
            throw new ApiException(409, ShopPublicationService.NO_CHANGES);
        }
        if (open != null && sameAsSubmission(shop, draft)) {
            throw new ApiException(409, ALREADY_SUBMITTED);
        }
        if (open == null && !full && !policy.requiresReview(shop, changes)) {
            publicationService.goLive(shop, draft.json().toString(), "partner:" + partner.id);
            ShopReviewEvent.record(shop, ShopReviewEvent.Type.PUBLISHED, actor, null);
            return new ShopReviewDtos.PublishResult("published", null, editorService.pageList(shop, null));
        }
        ShopReviewCycle cycle = submit(shop, partner, draft, changes, full, open, actor);
        return new ShopReviewDtos.PublishResult("submitted", cycle.id, editorService.pageList(shop, null));
    }

    // The frozen snapshot replaces an open one (at most one per shop); the cycle keeps its first
    // submission time, so the reminder deadline is not reset.
    private ShopReviewCycle submit(PartnerShop shop, Partner partner, ShopState draft, List<ShopDiff.Entry> changes,
                                   boolean full, ShopReviewCycle open, String actor) {
        ShopSnapshot.delete("shop = ?1 and kind = ?2", shop, ShopSnapshot.Kind.SUBMITTED);
        ShopSnapshot.flush();
        Instant now = Instant.now();
        ShopSnapshot snapshot = new ShopSnapshot();
        snapshot.shop = shop;
        snapshot.kind = ShopSnapshot.Kind.SUBMITTED;
        snapshot.content = draft.json().toString();
        snapshot.createdAt = now;
        snapshot.createdBy = "partner:" + partner.id;
        snapshot.persist();

        ShopReviewCycle cycle = open;
        if (cycle == null) {
            cycle = new ShopReviewCycle();
            cycle.shop = shop;
            cycle.firstSubmittedAt = now;
        }
        cycle.lastSubmittedAt = now;
        cycle.fullReview = cycle.fullReview || full;
        cycle.submittedBy = actor;
        cycle.settingsRevisionAtSubmit = settingsService.revision(shop.partner.company);
        cycle.changes = json(changes);
        if (!cycle.isPersistent()) {
            cycle.persist();
        }
        ShopReviewEvent.record(shop, open == null ? ShopReviewEvent.Type.SUBMITTED : ShopReviewEvent.Type.REPLACED,
                actor, null);
        ShopSnapshot.flush();
        return cycle;
    }

    // "Einreichung zurückziehen": draft and live shop stay as they are.
    @Transactional
    public void withdraw(Partner partner, String actor) {
        PartnerShop shop = publicationService.lockedShop(partner);
        ShopReviewCycle cycle = ShopReviewCycle.openFor(shop).orElseThrow(() -> new ApiException(409, NO_SUBMISSION));
        close(cycle, ShopReviewCycle.Outcome.WITHDRAWN, actor, null);
        ShopReviewEvent.record(shop, ShopReviewEvent.Type.WITHDRAWN, actor, null);
    }

    // "Freischaltung zurücknehmen" (caller holds the shop lock): the open submission is withdrawn.
    void closeOnRevoke(PartnerShop shop, String actor) {
        ShopReviewCycle.openFor(shop).ifPresent(cycle -> {
            close(cycle, ShopReviewCycle.Outcome.WITHDRAWN, actor, null);
            ShopReviewEvent.record(shop, ShopReviewEvent.Type.WITHDRAWN, actor, null);
        });
    }

    // ---- Company ----

    // Open submissions of enabled shops of this company, oldest first.
    public List<ShopReviewDtos.ListItem> list(CompanyProfile company) {
        LocalDate today = LocalDate.now(ZONE);
        return openCycles(company).stream().map(cycle -> new ShopReviewDtos.ListItem(cycle.id, cycle.shop.partner.id,
                cycle.shop.partner.displayName(), cycle.shop.kennung, isFull(cycle), cycle.firstSubmittedAt,
                cycle.lastSubmittedAt, waiting(cycle, today))).toList();
    }

    public long count(CompanyProfile company) {
        return ShopReviewCycle.count("closedAt is null and shop.partner.company = ?1 and shop.enabledAt is not null"
                + " and shop.revokedAt is null", company);
    }

    static List<ShopReviewCycle> openCycles(CompanyProfile company) {
        return ShopReviewCycle.<ShopReviewCycle>find("select c from ShopReviewCycle c join fetch c.shop s"
                + " join fetch s.partner p where c.closedAt is null and p.company = ?1 and s.enabledAt is not null"
                + " and s.revokedAt is null order by c.firstSubmittedAt, c.id", company).list();
    }

    static int waiting(ShopReviewCycle cycle, LocalDate today) {
        return WorkingDays.between(LocalDate.ofInstant(cycle.firstSubmittedAt, ZONE), today);
    }

    public ShopReviewDtos.Detail detail(CompanyProfile company, Long id) {
        ShopReviewCycle cycle = openCycle(company, id);
        PartnerShop shop = cycle.shop;
        ShopSnapshot submitted = submitted(shop);
        ShopState after = new ShopState(pageService.parse(submitted.content));
        ShopState live = pageService.snapshot(shop, ShopSnapshot.Kind.LIVE).orElse(null);
        boolean full = isFull(cycle);
        Partner partner = shop.partner;
        return new ShopReviewDtos.Detail(cycle.id, submitted.id, partner.id, partner.displayName(), shop.kennung, full,
                cycle.firstSubmittedAt, cycle.lastSubmittedAt, cycle.submittedBy, waiting(cycle, LocalDate.now(ZONE)),
                settingsService.revision(company) != cycle.settingsRevisionAtSubmit,
                shopService.legalBlocked(company),
                ShopDiff.compute(live == null ? null : resolver.editorState(shop, live), resolver.editorState(shop, after)),
                full || live == null ? null : side(shop, live), side(shop, after), PublicShopDto.from(shop, false),
                catalogService.articles(partner).stream().map(PublicArticleDto::forPreview).toList(),
                catalogService.categories(partner));
    }

    // Shop of an open review of this company (images of the review view).
    public PartnerShop shop(CompanyProfile company, Long id) {
        return openCycle(company, id).shop;
    }

    // Both sides as visitors would see them under the company's current shop settings.
    private ShopReviewDtos.Side side(PartnerShop shop, ShopState state) {
        ShopState effective = resolver.visitorState(shop, state);
        return new ShopReviewDtos.Side(effective.json(), PublicNavigationDto.of(shop, effective, pageService));
    }

    // Approval (Decision 1): PREVIOUS deleted, LIVE becomes PREVIOUS, the submission becomes LIVE;
    // a full review also releases the shop and clears a takedown.
    @Transactional
    public void approve(CompanyProfile company, Long id, Long snapshotId, String actor) {
        ShopReviewCycle cycle = lockedOpenCycle(company, id, snapshotId);
        PartnerShop shop = cycle.shop;
        if (shopService.legalBlocked(company)) {
            throw new ApiException(409, PartnerShopService.LEGAL_MISSING);
        }
        ShopSnapshot submitted = submitted(shop);
        boolean full = isFull(cycle);
        publicationService.goLive(shop, submitted.content, submitted.createdBy);
        if (full) {
            if (shop.releasedAt == null) {
                shop.releasedAt = Instant.now();
            }
            shop.offlineByCompany = false;
            shop.offlineReason = null;
        }
        close(cycle, ShopReviewCycle.Outcome.APPROVED, actor, null);
        ShopReviewEvent.record(shop, ShopReviewEvent.Type.APPROVED, actor, null);
    }

    // Rejection: the submission is discarded, live shop and draft stay; the partner sees the reason.
    @Transactional
    public void reject(CompanyProfile company, Long id, Long snapshotId, String reason, String actor) {
        String text = reason == null ? "" : reason.strip();
        if (text.length() < 10 || text.length() > 500) {
            throw new ApiException(400, REASON);
        }
        ShopReviewCycle cycle = lockedOpenCycle(company, id, snapshotId);
        close(cycle, ShopReviewCycle.Outcome.REJECTED, actor, text);
        ShopReviewEvent.record(cycle.shop, ShopReviewEvent.Type.REJECTED, actor, text);
    }

    // Shop row lock first (same order as the partner's publication), then the cycle is re-read.
    private ShopReviewCycle lockedOpenCycle(CompanyProfile company, Long id, Long snapshotId) {
        ShopReviewCycle cycle = openCycle(company, id);
        if (!cycle.shop.enabled()) {
            throw new ApiException(409, PartnerShopService.NOT_ENABLED_COMPANY);
        }
        PartnerShop.getEntityManager().refresh(cycle.shop, LockModeType.PESSIMISTIC_WRITE);
        ShopReviewCycle.getEntityManager().refresh(cycle);
        if (!cycle.open()) {
            throw new ApiException(404, NOT_FOUND);
        }
        // Enablement withdrawn while the company was deciding.
        if (!cycle.shop.enabled()) {
            throw new ApiException(409, PartnerShopService.NOT_ENABLED_COMPANY);
        }
        if (snapshotId == null || submitted(cycle.shop).id != snapshotId.longValue()) {
            throw new ApiException(409, REPLACED);
        }
        return cycle;
    }

    // Scoped to the calling company: a foreign or closed review is answered like an unknown one.
    private static ShopReviewCycle openCycle(CompanyProfile company, Long id) {
        ShopReviewCycle cycle = id == null ? null : ShopReviewCycle.findById(id);
        if (cycle == null || !cycle.open() || !cycle.shop.partner.company.id.equals(company.id)
                || !cycle.shop.enabled()) {
            throw new ApiException(404, NOT_FOUND);
        }
        return cycle;
    }

    private static ShopSnapshot submitted(PartnerShop shop) {
        return ShopSnapshot.of(shop, ShopSnapshot.Kind.SUBMITTED).orElseThrow(() -> new ApiException(404, NOT_FOUND));
    }

    private static void close(ShopReviewCycle cycle, ShopReviewCycle.Outcome outcome, String actor, String reason) {
        ShopSnapshot.delete("shop = ?1 and kind = ?2", cycle.shop, ShopSnapshot.Kind.SUBMITTED);
        cycle.closedAt = Instant.now();
        cycle.closedBy = actor;
        cycle.outcome = outcome;
        cycle.reason = reason;
        ShopSnapshot.flush();
    }

    // ---- Status for "Mein Webshop", the builder and the "Webshop" dialog ----

    public ShopReviewDtos.Submission submission(PartnerShop shop) {
        return ShopReviewDtos.Submission.of(ShopReviewCycle.openFor(shop).orElse(null));
    }

    // Reason and change list of the last rejection until the next submission.
    public ShopReviewDtos.Rejection lastRejection(PartnerShop shop) {
        return ShopReviewCycle.latest(shop)
                .filter(cycle -> cycle.outcome == ShopReviewCycle.Outcome.REJECTED)
                .map(cycle -> new ShopReviewDtos.Rejection(cycle.reason, cycle.closedAt, labels(cycle.changes)))
                .orElse(null);
    }

    public List<ShopReviewDtos.Event> history(PartnerShop shop) {
        return ShopReviewEvent.<ShopReviewEvent>find("shop = ?1 order by createdAt desc, id desc", shop).stream()
                .map(ShopReviewDtos.Event::of).toList();
    }

    // Exact comparison, the same as "Unveröffentlichte Änderungen"; ShopDiff may list nothing
    // for a difference it treats as equal (empty text against a missing value).
    private boolean sameAsLive(PartnerShop shop, ShopState draft) {
        return pageService.snapshot(shop, ShopSnapshot.Kind.LIVE).filter(draft::sameAs).isPresent();
    }

    private boolean sameAsSubmission(PartnerShop shop, ShopState draft) {
        return pageService.snapshot(shop, ShopSnapshot.Kind.SUBMITTED).filter(draft::sameAs).isPresent();
    }

    private String json(List<ShopDiff.Entry> changes) {
        try {
            return objectMapper.writeValueAsString(changes);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private List<String> labels(String changes) {
        try {
            List<ShopDiff.Entry> entries = objectMapper.readValue(Optional.ofNullable(changes).orElse("[]"),
                    new TypeReference<>() {
                    });
            return entries.stream().map(ShopDiff.Entry::label).toList();
        } catch (JsonProcessingException exception) {
            return List.of();
        }
    }
}
