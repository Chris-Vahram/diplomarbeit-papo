package at.papo.partnerportal.partner;

import at.papo.partnerportal.business.TradeRegisterIdentifierRequest;
import at.papo.partnerportal.business.TradeRegisterIdentifierValidator;
import at.papo.partnerportal.common.ApiException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

import java.time.Instant;
import java.util.UUID;

@ApplicationScoped
public class PartnerTradeProofService {

    @Inject
    EntityManager entityManager;

    @Inject
    TradeRegisterIdentifierValidator registerIdentifierValidator;

    public static final String NO_PROOF_VERSION = "NONE";

    @Transactional
    public PartnerTradeProofDto replace(Partner owner, TradeRegisterIdentifierRequest registerRequest,
            byte[] data, String filename, String declaredContentType) {
        return replace(owner, registerRequest, data, filename, declaredContentType,
                PartnerTradeProofSource.PARTNER, null);
    }

    /** Company upload: allowed for inactive partners, guarded by the version the company saw. */
    @Transactional
    public PartnerTradeProofDto replaceByCompany(Partner owner, TradeRegisterIdentifierRequest registerRequest,
            byte[] data, String filename, String declaredContentType, String expectedVersion) {
        if (expectedVersion == null || expectedVersion.isBlank()) {
            throw new ApiException(400, "Erwartete Nachweisversion fehlt. Bitte den Nachweis neu laden.");
        }
        return replace(owner, registerRequest, data, filename, declaredContentType,
                PartnerTradeProofSource.COMPANY, expectedVersion.trim());
    }

    private PartnerTradeProofDto replace(Partner owner, TradeRegisterIdentifierRequest registerRequest,
            byte[] data, String filename, String declaredContentType, PartnerTradeProofSource source,
            String expectedVersion) {
        String contentType = PartnerTradeProofValidator.validate(data, filename, declaredContentType);
        var registerIdentifier = registerIdentifierValidator.normalize(registerRequest);

        Partner lockedOwner = entityManager.find(Partner.class, owner.id, LockModeType.PESSIMISTIC_WRITE);
        if (lockedOwner == null) {
            throw new ApiException(404, "Partner nicht gefunden.");
        }
        if (source == PartnerTradeProofSource.PARTNER && !lockedOwner.active) {
            throw new ApiException(403, "Ihr Zugang wurde deaktiviert. Bitte wenden Sie sich an die Firma.");
        }
        PartnerTradeProof proof = PartnerTradeProof.find("partner", lockedOwner).firstResult();
        if (expectedVersion != null
                && !expectedVersion.equals(proof == null ? NO_PROOF_VERSION : proof.version)) {
            throw new ApiException(409, "Der Nachweis wurde inzwischen geändert. Bitte erneut laden.");
        }
        if (proof == null) {
            proof = new PartnerTradeProof();
            proof.partner = lockedOwner;
        }
        proof.registerIdentifier = registerIdentifier;
        proof.version = UUID.randomUUID().toString();
        proof.data = data;
        proof.contentType = contentType;
        proof.filename = safeFilename(filename);
        proof.sizeBytes = data.length;
        proof.uploadedAt = Instant.now();
        proof.status = PartnerTradeProofStatus.PENDING;
        proof.reviewedAt = null;
        proof.rejectionReason = null;
        proof.companyUploadVersion = source == PartnerTradeProofSource.COMPANY ? proof.version : null;
        if (proof.id == null) {
            proof.persist();
        }
        return PartnerTradeProofDto.from(proof);
    }

    public PartnerTradeProof find(Partner owner) {
        return PartnerTradeProof.find("partner.id", owner.id).firstResult();
    }

    public PartnerTradeProofDto status(Partner owner) {
        return PartnerTradeProofDto.from(find(owner));
    }

    @Transactional
    public PartnerTradeProofDownload download(Partner owner) {
        return download(owner, null);
    }

    /** Download; when {@code expectedVersion} is given, it must still be the current version. */
    @Transactional
    public PartnerTradeProofDownload download(Partner owner, String expectedVersion) {
        // Shared lock on the partner row: replace() takes the write lock, so version check and the
        // lazy file read below see the same proof (no replacement can commit in between).
        entityManager.find(Partner.class, owner.id, LockModeType.PESSIMISTIC_READ);
        PartnerTradeProof proof = find(owner);
        if (proof == null) {
            throw new ApiException(404, "Nachweis nicht gefunden.");
        }
        if (expectedVersion != null && !expectedVersion.isBlank() && !expectedVersion.equals(proof.version)) {
            throw new ApiException(409, "Der Nachweis wurde inzwischen ersetzt. Bitte erneut laden.");
        }
        return new PartnerTradeProofDownload(proof.data, proof.contentType, proof.filename);
    }

    @Transactional
    public PartnerTradeProofDto review(Partner owner, PartnerTradeProofReviewRequest request) {
        Partner lockedOwner = entityManager.find(Partner.class, owner.id, LockModeType.PESSIMISTIC_WRITE);
        if (lockedOwner == null) {
            throw new ApiException(404, "Partner nicht gefunden.");
        }
        PartnerTradeProof proof = PartnerTradeProof.find("partner.id", lockedOwner.id).firstResult();
        if (proof == null) {
            throw new ApiException(404, "Nachweis nicht gefunden.");
        }
        if (!proof.version.equals(request.version())) {
            throw new ApiException(409, "Der Nachweis wurde inzwischen ersetzt. Bitte erneut laden.");
        }
        if (request.status() != PartnerTradeProofStatus.ACCEPTED
                && request.status() != PartnerTradeProofStatus.REJECTED) {
            throw new ApiException(400, "Prüfstatus muss akzeptiert oder abgelehnt sein.");
        }
        proof.status = request.status();
        proof.reviewedAt = Instant.now();
        proof.rejectionReason = request.status() == PartnerTradeProofStatus.REJECTED
                && request.rejectionReason() != null && !request.rejectionReason().isBlank()
                        ? request.rejectionReason().trim() : null;
        return PartnerTradeProofDto.from(proof);
    }

    public static String safeFilename(String filename) {
        String candidate = filename == null ? "" : filename.replace('\\', '/');
        int slash = candidate.lastIndexOf('/');
        candidate = slash >= 0 ? candidate.substring(slash + 1) : candidate;
        candidate = candidate.replaceAll("[^\\p{L}\\p{N}._ -]", "_").trim();
        if (candidate.isEmpty()) {
            candidate = "nachweis";
        }
        if (candidate.length() > 255) {
            candidate = candidate.substring(0, 255);
        }
        return candidate;
    }
}
