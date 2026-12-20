package at.papo.partnerportal.security;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.jwt.JsonWebToken;

// Readable name of the acting login for history entries (level changes, commission movements):
// preferred_username of the verified token, the subject if the claim is missing.
@RequestScoped
public class CurrentActor {

    @Inject
    JsonWebToken jwt;

    public String name() {
        String username = jwt.getClaim("preferred_username");
        return username == null || username.isBlank() ? jwt.getSubject() : username;
    }
}
