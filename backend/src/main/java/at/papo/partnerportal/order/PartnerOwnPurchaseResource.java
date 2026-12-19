package at.papo.partnerportal.order;

import at.papo.partnerportal.security.CurrentPartner;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

// Partner: own start value, cumulative own-purchase PP and remaining PP per threshold model, read
// only (partner-own-order "PP start value with history"); scoped via CurrentPartner.
@Path("/api/partner/own-purchase")
@RolesAllowed("partner")
@Produces(MediaType.APPLICATION_JSON)
public class PartnerOwnPurchaseResource {

    @Inject
    CurrentPartner currentPartner;

    @Inject
    OwnPurchaseService service;

    @GET
    public OwnPurchaseService.ProgressDto get() {
        return service.progress(currentPartner.resolve());
    }
}
