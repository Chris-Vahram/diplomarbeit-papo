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
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.hibernate.exception.ConstraintViolationException;
import org.jboss.logging.Logger;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@ApplicationScoped
public class PartnerShopService {

    private static final Logger LOG = Logger.getLogger(PartnerShopService.class);
    private static final int CREATE_ATTEMPTS = 3;

    // papo.shop.public-enabled: when false, no shop is publicly reachable on this deployment.
    @ConfigProperty(name = "papo.shop.public-enabled")
    boolean publicEnabled;

    // papo.environment: production refuses releases and takes shops offline while any legal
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

    // The record is created lazily from plain GETs, so company and partner may race on the
    // first visit, and two equally named partners may race on the same identifier. The insert
    // therefore runs in its own transaction; a unique-constraint loser re-reads (and, on an
    // identifier clash, retries with the next suffix) instead of surfacing a 500.
    public PartnerShop findOrCreate(Partner partner) {
        for (int attempt = 0; attempt < CREATE_ATTEMPTS; attempt++) {
            PartnerShop existing = PartnerShop.find("partner", partner).firstResult();
            if (existing != null) {
                return existing;
            }
            try {
                QuarkusTransaction.requiringNew().run(() -> create(partner.id));
            } catch (RuntimeException exception) {
                if (!isUniqueViolation(exception)) {
                    throw exception;
                }
                LOG.debugf("Concurrent shop creation for partner %d, re-reading", partner.id);
            }
        }
        PartnerShop created = PartnerShop.find("partner", partner).firstResult();
        if (created == null) {
            throw new ApiException(409, "Der Webshop konnte gerade nicht angelegt werden. Bitte erneut versuchen.");
        }
        return created;
    }

    private void create(Long partnerId) {
        Partner partner = Partner.findById(partnerId);
        PartnerShop shop = new PartnerShop();
        shop.partner = partner;
        shop.kennung = ShopKennung.suggest(partner.displayName(), this::isTaken);
        shop.createdAt = Instant.now();
        shop.persist();
        pageService.ensureDefaults(shop);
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
        return status(shop, hasAvailableArticles(shop.partner), legalBlocked(shop.partner.company));
    }

    private ShopStatus status(PartnerShop shop, boolean hasAvailableArticles, boolean legalBlocked) {
        if (shop.releasedAt == null) {
            return ShopStatus.NOT_RELEASED;
        }
        if (shop.offlineByCompany) {
            return ShopStatus.OFFLINE_COMPANY;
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
                draftChanged(shop));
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
        PartnerShop shop = findOrCreate(partner);
        String kennung = ShopKennung.requireValid(input);
        if (!kennung.equals(shop.kennung)) {
            if (isTaken(kennung)) {
                throw new ApiException(409, "Diese Kennung ist bereits vergeben.");
            }
            shop.kennung = kennung;
        }
        return toDto(shop);
    }

    // First release and re-release after a takedown; re-release clears the reason.
    @Transactional
    public PartnerShopDto release(Partner partner) {
        PartnerShop shop = findOrCreate(partner);
        if (legalBlocked(partner.company)) {
            throw new ApiException(409, LEGAL_MISSING);
        }
        if (shop.releasedAt == null) {
            shop.releasedAt = Instant.now();
        }
        shop.offlineByCompany = false;
        shop.offlineReason = null;
        return toDto(shop);
    }

    @Transactional
    public PartnerShopDto takeOffline(Partner partner, String reason) {
        PartnerShop shop = findOrCreate(partner);
        if (shop.releasedAt == null) {
            throw new ApiException(409, "Der Shop ist noch nicht freigegeben.");
        }
        shop.offlineByCompany = true;
        shop.offlineReason = reason.strip();
        return toDto(shop);
    }

    // Company partner table: one row per existing shop, status computed with two queries
    // instead of one enablement count per partner. Partners without a record have no shop yet.
    public List<CompanyShopOverviewDto> overview() {
        var company = currentCompany.resolve();
        boolean legalBlocked = legalBlocked(company);
        Set<Long> withArticles = new HashSet<>(ProductEnablement.getEntityManager().createQuery(
                "select distinct e.partner.id from ProductEnablement e where e.product.available = true"
                        + " and e.partner.company = ?1", Long.class)
                .setParameter(1, company)
                .getResultList());
        return PartnerShop.<PartnerShop>find("select s from PartnerShop s join fetch s.partner where s.partner.company = ?1",
                        company).list().stream()
                .map(shop -> new CompanyShopOverviewDto(shop.partner.id, shop.kennung,
                        status(shop, withArticles.contains(shop.partner.id), legalBlocked)))
                .toList();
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
