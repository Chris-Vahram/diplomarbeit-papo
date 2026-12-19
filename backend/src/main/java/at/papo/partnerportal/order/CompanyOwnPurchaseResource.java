package at.papo.partnerportal.order;

import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

// Company: own-purchase PP start value of a partner with history (partner-own-order).
@Path("/api/company/partners/{partnerId}/own-purchase")
@RolesAllowed("company")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CompanyOwnPurchaseResource {

    @Inject
    OwnPurchaseService service;

    @GET
    public OwnPurchaseService.CompanyViewDto get(@PathParam("partnerId") Long partnerId) {
        return service.companyView(partnerId);
    }

    @PUT
    @Path("/start")
    public OwnPurchaseService.CompanyViewDto setStart(@PathParam("partnerId") Long partnerId,
            OwnPurchaseService.StartChangeRequest request) {
        return service.setStart(partnerId, request);
    }
}
