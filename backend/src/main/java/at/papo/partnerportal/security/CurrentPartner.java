package at.papo.partnerportal.security;

import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.partner.PartnerLogin;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import org.eclipse.microprofile.jwt.JsonWebToken;

// Resolves the authenticated partner's own Partner record from the verified OIDC subject
// (bind-partner-login-to-oidc-subject) - never trust a client-supplied partner id
// (docs/CONVENTIONS.md). Username, e-mail and partner number are not identity.
@RequestScoped
public class CurrentPartner {

    private static final String UNLINKED = "Kein Partnerkonto mit diesem Login verknüpft.";

    @Inject
    JsonWebToken jwt;

    public Partner resolve() {
        Partner partner = login().partner;
        if (!partner.active) {
            throw new ApiException(403, "Ihr Zugang wurde deaktiviert. Bitte wenden Sie sich an die Firma.");
        }
        return partner;
    }

    // The calling login itself; never expose its subject.
    public PartnerLogin login() {
        PartnerLogin login = PartnerLogin.find("oidcSubject", jwt.getSubject()).firstResult();
        if (login == null || login.revokedAt != null) {
            throw new ApiException(403, UNLINKED);
        }
        return login;
    }

    // Current state of the login under a shared lock until the end of the transaction: a request that
    // waits for another lock must not use a name or an access that was changed meanwhile.
    public PartnerLogin lockLogin() {
        PartnerLogin login = login();
        PartnerLogin.getEntityManager().refresh(login, LockModeType.PESSIMISTIC_READ);
        if (login.revokedAt != null) {
            throw new ApiException(403, UNLINKED);
        }
        return login;
    }
}
