package at.papo.partnerportal.legal;

import at.papo.partnerportal.security.CurrentCompany;
import at.papo.partnerportal.security.CurrentPartner;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

// Confirmation texts for partner orders and company manual orders (order-confirmation-with-legal-consent
// D7). The company comes from the login only: the partner's company or the company user's own.
@Path("/api/order-confirmation-texts")
@RolesAllowed({"partner", "company"})
@Produces(MediaType.APPLICATION_JSON)
public class OrderConfirmationTextsResource {

    @Inject
    SecurityIdentity identity;

    @Inject
    CurrentPartner currentPartner;

    @Inject
    CurrentCompany currentCompany;

    @GET
    public OrderConfirmationTextsDto get() {
        return OrderConfirmationTextsDto.from(identity.hasRole("company")
                ? currentCompany.resolve() : currentPartner.resolve().company);
    }
}
