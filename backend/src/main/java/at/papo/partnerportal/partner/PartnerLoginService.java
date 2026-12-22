package at.papo.partnerportal.partner;

import at.papo.partnerportal.business.CompanyLogin;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.security.LoginSubjectLock;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.time.Instant;
import java.util.List;

// Company-only management of partner login bindings (partner-management spec, "Partner form
// and API without Keycloak username field").
@ApplicationScoped
public class PartnerLoginService {

    static final String DUPLICATE = "Dieses Login ist bereits mit einem Partner verknüpft.";

    @Inject
    JsonWebToken jwt;

    @Inject
    PartnerService partnerService;

    public List<PartnerLoginDto> list(Long partnerId) {
        Partner partner = findPartner(partnerId);
        return PartnerLogin.<PartnerLogin>find("partner = ?1 order by id", partner).stream()
                .map(PartnerLoginDto::from)
                .toList();
    }

    @Transactional
    public PartnerLoginDto add(Long partnerId, PartnerLoginRequest request) {
        Partner partner = findPartner(partnerId);
        String subject = request.oidcSubject().trim();
        // Serialises concurrent bindings of the same subject (partner and company side share the
        // key) until commit, so the checks below are race-free and no unique constraint fires.
        LoginSubjectLock.lock(subject);
        if (CompanyLogin.count("oidcSubject", subject) > 0) {
            throw new ApiException(409, "Dieses Login ist bereits mit einem Firmenkonto verknüpft.");
        }
        String personName = personName(request.personName());
        PartnerLogin existing = PartnerLogin.<PartnerLogin>find("oidcSubject", subject)
                .withLock(LockModeType.PESSIMISTIC_WRITE).firstResult();
        if (existing != null) {
            // Re-adding a revoked subject of the same partner reactivates it; anything else collides.
            if (existing.revokedAt != null && existing.partner.id.equals(partner.id)) {
                existing.revokedAt = null;
                existing.revokedBy = null;
                existing.personName = personName;
                return PartnerLoginDto.from(existing);
            }
            throw new ApiException(409, DUPLICATE);
        }
        PartnerLogin login = new PartnerLogin();
        login.oidcSubject = subject;
        login.partner = partner;
        login.personName = personName;
        login.createdBy = jwt.getSubject();
        login.persist();
        return PartnerLoginDto.from(login);
    }

    // For typos and changed names. Confirmed instructions keep a copy of the old name.
    @Transactional
    public PartnerLoginDto rename(Long partnerId, Long loginId, PartnerLoginRequest.Person request) {
        PartnerLogin login = lockLogin(partnerId, loginId);
        if (login.revokedAt != null) {
            throw new ApiException(409, "Dieses Login wurde bereits entfernt.");
        }
        login.personName = personName(request.personName());
        return PartnerLoginDto.from(login);
    }

    @Transactional
    public void revoke(Long partnerId, Long loginId) {
        PartnerLogin login = lockLogin(partnerId, loginId);
        if (login.revokedAt == null) {
            login.revokedAt = Instant.now();
            login.revokedBy = jwt.getSubject();
        }
    }

    // Every change writes the whole row: without the lock a parallel rename could write an old
    // revokedAt back and restore the access.
    private PartnerLogin lockLogin(Long partnerId, Long loginId) {
        Partner partner = findPartner(partnerId);
        PartnerLogin login = PartnerLogin.<PartnerLogin>find("id = ?1 and partner = ?2", loginId, partner)
                .withLock(LockModeType.PESSIMISTIC_WRITE).firstResult();
        if (login == null) {
            throw new ApiException(404, "Login nicht gefunden.");
        }
        return login;
    }

    private static String personName(String value) {
        String name = value == null ? "" : value.strip();
        if (name.length() > 120 || name.chars().anyMatch(Character::isISOControl)) {
            throw new ApiException(400, "Der Name darf höchstens 120 Zeichen und keine Steuerzeichen enthalten.");
        }
        return name.isEmpty() ? null : name;
    }

    private Partner findPartner(Long partnerId) {
        return partnerService.findOrThrow(partnerId);
    }
}
