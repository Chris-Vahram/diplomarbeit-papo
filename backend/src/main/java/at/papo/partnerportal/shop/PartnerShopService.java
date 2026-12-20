package at.papo.partnerportal.shop;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.business.LegalText;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.common.DeploymentEnvironment;
import at.papo.partnerportal.enablement.ProductEnablement;
import at.papo.partnerportal.partner.Partner;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.hibernate.exception.ConstraintViolationException;
import org.jboss.logging.Logger;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@ApplicationScoped
public class PartnerShopService {

    private static final Logger LOG = Logger.getLogger(PartnerShopService.class);
    private static final int CREATE_ATTEMPTS = 3;

    // papo.shop.public-enabled: when false, no shop is publicly reachable on this deployment.
    @ConfigProperty(name = "papo.shop.public-enabled")
    boolean publicEnabled;

    // papo.environment: production refuses approvals and takes shops offline while any legal
    // text of the selling company is missing (shop-legal spec "release gate").
    @ConfigProperty(name = "papo.environment")
    DeploymentEnvironment environment;

    @Inject
    at.papo.partnerportal.security.CurrentCompany currentCompany;

    @Inject
    ShopPageService pageService;

    // Same text for unknown and unreachable shops, so the public API does not reveal existence.
    public static final String NOT_REACHABLE = "Dieser Shop ist derzeit nicht erreichbar.";
    public static final String LEGAL_MISSING = "Bitte zuerst alle Rechtstexte im Firmenprofil hinterlegen.";

    public static final String NOT_ENABLED_PARTNER = "Der Webshop ist für Sie nicht freigeschaltet.";
    public static final String NOT_ENABLED_COMPANY = "Der Webshop ist für diesen Partner nicht freigeschaltet.";
    public static final String ALREADY_ENABLED = "bereits freigeschaltet";
    static final String KENNUNG_TAKEN = "Diese Kennung ist bereits vergeben.";

    @Inject
    at.papo.partnerportal.security.CurrentActor currentActor;

    @Inject
    ShopReviewService reviewService;

    public Optional<PartnerShop> find(Partner partner) {
        return PartnerShop.<PartnerShop>find("partner", partner).firstResultOptional();
    }

    public boolean isEnabled(Partner partner) {
        return find(partner).filter(PartnerShop::enabled).isPresent();
    }

    // Every partner shop endpoint: no record is ever created here (add-shop-enablement).
    public PartnerShop requireEnabled(Partner partner) {
        return find(partner).filter(PartnerShop::enabled)
                .orElseThrow(() -> new ApiException(403, NOT_ENABLED_PARTNER));
    }

    // Company actions that need an enabled shop (identifier, takedown).
    private PartnerShop requireEnabledForCompany(Partner partner) {
        return find(partner).filter(PartnerShop::enabled)
                .orElseThrow(() -> new ApiException(409, NOT_ENABLED_COMPANY));
    }

    // "Webshop" dialog: the existing shop, or for a partner without one the not-enabled view
    // with the identifier the company would get as suggestion.
    public PartnerShopDto companyView(Partner partner) {
        return find(partner).map(this::toDto).orElseGet(() -> PartnerShopDto.notEnabled(
                ShopKennung.suggest(partner.displayName(), this::isTaken), publicEnabled,
                LegalText.missing(partner.company).size(), environment == DeploymentEnvironment.PRODUCTION));
    }

    // Single enablement with the identifier the company confirmed (null = keep / suggest).
    // Runs in its own transaction so a concurrent enablement or identifier clash becomes a 409.
    public PartnerShopDto enable(Partner partner, String kennung) {
        String actor = currentActor.name();
        Long partnerId = partner.id;
        if (kennung == null || kennung.isBlank()) {
            String skipped = enableSuggested(partnerId, actor);
            if (skipped != null) {
                throw new ApiException(409, ALREADY_ENABLED.equals(skipped)
                        ? "Der Webshop ist bereits freigeschaltet."
                        : "Die Kennung konnte nicht vergeben werden. Bitte erneut versuchen.");
            }
            return toDto(find(partner).orElseThrow());
        }
        try {
            QuarkusTransaction.requiringNew().run(() -> enableInTransaction(partnerId, kennung, actor));
        } catch (RuntimeException exception) {
            if (!isUniqueViolation(exception)) {
                throw exception;
            }
            throw new ApiException(409, find(partner).isPresent()
                    ? "Der Webshop ist bereits freigeschaltet." : KENNUNG_TAKEN);
        }
        return toDto(find(partner).orElseThrow());
    }

    void enableInTransaction(Long partnerId, String input, String actor) {
        Partner partner = Partner.findById(partnerId);
        String kennung = input == null || input.isBlank() ? null : ShopKennung.requireValid(input);
        PartnerShop shop = find(partner).orElse(null);
        if (shop != null && shop.enabled()) {
            throw new ApiException(409, "Der Webshop ist bereits freigeschaltet.");
        }
        if (shop == null) {
            shop = new PartnerShop();
            shop.partner = partner;
            shop.createdAt = Instant.now();
        }
        if (kennung != null && !kennung.equals(shop.kennung)) {
            if (isTaken(kennung)) {
                throw new ApiException(409, KENNUNG_TAKEN);
            }
            shop.kennung = kennung;
        } else if (shop.kennung == null) {
            shop.kennung = ShopKennung.suggest(partner.displayName(), this::isTaken);
        }
        // Re-enabling restores all data, but going online again needs a new release (Decision 3).
        shop.enabledAt = Instant.now();
        shop.enabledBy = actor;
        shop.revokedAt = null;
        shop.revokedBy = null;
        shop.releasedAt = null;
        if (!shop.isPersistent()) {
            shop.persist();
            pageService.ensureDefaults(shop);
        }
        PartnerShop.flush();
    }

    // Bulk enablement (Decision 4): one transaction per partner, identifiers suggested
    // automatically; a later partner sees the identifiers the earlier ones just got.
    public BulkEnableResult enableAll(List<Long> partnerIds) {
        var company = currentCompany.resolve();
        String actor = currentActor.name();
        List<BulkEnableResult.Enabled> enabled = new ArrayList<>();
        List<BulkEnableResult.Skipped> skipped = new ArrayList<>();
        for (Long partnerId : new LinkedHashSet<>(partnerIds)) {
            Partner partner = partnerId == null ? null
                    : Partner.<Partner>find("id = ?1 and company = ?2", partnerId, company).firstResult();
            if (partner == null) {
                skipped.add(new BulkEnableResult.Skipped(partnerId, null, "Partner nicht gefunden"));
                continue;
            }
            String name = partner.displayName();
            String outcome = enableSuggested(partnerId, actor);
            if (outcome == null) {
                enabled.add(new BulkEnableResult.Enabled(partnerId, name,
                        find(partner).map(shop -> shop.kennung).orElse(null)));
            } else {
                skipped.add(new BulkEnableResult.Skipped(partnerId, name, outcome));
            }
        }
        return new BulkEnableResult(enabled, skipped);
    }

    // null = enabled; otherwise the German skip reason.
    private String enableSuggested(Long partnerId, String actor) {
        for (int attempt = 0; attempt < CREATE_ATTEMPTS; attempt++) {
            Boolean alreadyEnabled = QuarkusTransaction.requiringNew().call(
                    () -> find(Partner.findById(partnerId)).filter(PartnerShop::enabled).isPresent());
            if (alreadyEnabled) {
                return ALREADY_ENABLED;
            }
            try {
                QuarkusTransaction.requiringNew().run(() -> enableInTransaction(partnerId, null, actor));
                return null;
            } catch (RuntimeException exception) {
                if (!isUniqueViolation(exception)) {
                    if (exception instanceof ApiException api && api.getStatus() == 409) {
                        return ALREADY_ENABLED;
                    }
                    throw exception;
                }
                LOG.debugf("Concurrent shop enablement for partner %d, retrying", partnerId);
            }
        }
        return "Kennung konnte nicht vergeben werden";
    }

    // "Freischaltung zurücknehmen": offline for everyone, all data kept (Decision 1).
    @Transactional
    public PartnerShopDto revoke(Partner partner) {
        PartnerShop shop = requireEnabledForCompany(partner);
        PartnerShop.getEntityManager().refresh(shop, LockModeType.PESSIMISTIC_WRITE);
        if (!shop.enabled()) {
            throw new ApiException(409, NOT_ENABLED_COMPANY);
        }
        shop.revokedAt = Instant.now();
        shop.revokedBy = currentActor.name();
        // An open submission ends with the enablement; re-enabling starts without it.
        reviewService.closeOnRevoke(shop, currentActor.name());
        return toDto(shop);
    }

    private static boolean isUniqueViolation(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException) {
                return true;
            }
        }
        return false;
    }

    public ShopStatus status(PartnerShop shop) {
        return status(shop, hasAvailableArticles(shop.partner), legalBlocked(shop.partner.company),
                ShopReviewCycle.openFor(shop).isPresent());
    }

    private ShopStatus status(PartnerShop shop, boolean hasAvailableArticles, boolean legalBlocked,
                              boolean pendingReview) {
        if (!shop.enabled()) {
            return ShopStatus.NOT_ENABLED;
        }
        if (ShopReviewService.needsFullReview(shop)) {
            if (pendingReview) {
                return ShopStatus.IN_REVIEW;
            }
            return shop.releasedAt == null ? ShopStatus.NOT_RELEASED : ShopStatus.OFFLINE_COMPANY;
        }
        if (legalBlocked) {
            return ShopStatus.OFFLINE_LEGAL;
        }
        if (!shop.partner.active) {
            return ShopStatus.OFFLINE_INACTIVE;
        }
        if (!hasAvailableArticles) {
            return ShopStatus.OFFLINE_NO_ARTICLES;
        }
        return ShopStatus.ONLINE;
    }

    public PartnerShopDto toDto(PartnerShop shop) {
        return PartnerShopDto.from(shop, status(shop), publicEnabled,
                LegalText.missing(shop.partner.company).size(), environment == DeploymentEnvironment.PRODUCTION,
                draftChanged(shop), reviewService.submission(shop), reviewService.lastRejection(shop));
    }

    // Draft differs from the live snapshot (shop-publication "Change indicator"); computed, not stored.
    boolean draftChanged(PartnerShop shop) {
        return pageService.snapshot(shop, ShopSnapshot.Kind.LIVE)
                .map(live -> !pageService.draftState(shop).sameAs(live))
                .orElse(true);
    }

    // Only production deployments enforce the gate; staging releases with placeholders.
    boolean legalBlocked(CompanyProfile company) {
        return environment == DeploymentEnvironment.PRODUCTION && !LegalText.missing(company).isEmpty();
    }

    @Transactional
    public PartnerShopDto changeKennung(Partner partner, String input) {
        PartnerShop shop = requireEnabledForCompany(partner);
        String kennung = ShopKennung.requireValid(input);
        if (!kennung.equals(shop.kennung)) {
            if (isTaken(kennung)) {
                throw new ApiException(409, KENNUNG_TAKEN);
            }
            shop.kennung = kennung;
        }
        return toDto(shop);
    }

    @Transactional
    public PartnerShopDto takeOffline(Partner partner, String reason) {
        PartnerShop shop = requireEnabledForCompany(partner);
        if (shop.releasedAt == null) {
            throw new ApiException(409, "Der Shop ist noch nicht freigegeben.");
        }
        shop.offlineByCompany = true;
        shop.offlineReason = reason.strip();
        return toDto(shop);
    }

    // Company partner table: one row per partner of the company, status computed with three
    // queries instead of one lookup per partner. Partners without a record are not enabled.
    public List<CompanyShopOverviewDto> overview() {
        var company = currentCompany.resolve();
        boolean legalBlocked = legalBlocked(company);
        Set<Long> withArticles = new HashSet<>(ProductEnablement.getEntityManager().createQuery(
                "select distinct e.partner.id from ProductEnablement e where e.product.available = true"
                        + " and e.partner.company = ?1", Long.class)
                .setParameter(1, company)
                .getResultList());
        Set<Long> pending = new HashSet<>(ShopReviewCycle.getEntityManager().createQuery(
                "select c.shop.id from ShopReviewCycle c where c.closedAt is null and c.shop.partner.company = ?1",
                Long.class).setParameter(1, company).getResultList());
        Map<Long, PartnerShop> shops = new HashMap<>();
        PartnerShop.<PartnerShop>find("select s from PartnerShop s join fetch s.partner where s.partner.company = ?1",
                company).list().forEach(shop -> shops.put(shop.partner.id, shop));
        List<Long> partnerIds = Partner.getEntityManager()
                .createQuery("select p.id from Partner p where p.company = ?1 order by p.id", Long.class)
                .setParameter(1, company)
                .getResultList();
        return partnerIds.stream().map(partnerId -> {
            PartnerShop shop = shops.get(partnerId);
            if (shop == null) {
                return new CompanyShopOverviewDto(partnerId, null, ShopStatus.NOT_ENABLED, false);
            }
            boolean pendingReview = shop.enabled() && pending.contains(shop.id);
            return new CompanyShopOverviewDto(partnerId, shop.kennung,
                    status(shop, withArticles.contains(partnerId), legalBlocked, pendingReview), pendingReview);
        }).toList();
    }

    // Public lookup: present only for released shops that are currently online, and only
    // while public shops are enabled on this deployment (same 404 otherwise).
    public Optional<PartnerShop> findOnline(String kennung) {
        if (!publicEnabled || !ShopKennung.isValid(kennung)) {
            return Optional.empty();
        }
        return PartnerShop.<PartnerShop>find("kennung", kennung).firstResultOptional()
                .filter(shop -> status(shop) == ShopStatus.ONLINE);
    }

    boolean hasAvailableArticles(Partner partner) {
        return ProductEnablement.count("partner = ?1 and product.available = true", partner) > 0;
    }

    private boolean isTaken(String kennung) {
        return PartnerShop.count("kennung", kennung) > 0;
    }
}
