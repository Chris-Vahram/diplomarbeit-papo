package at.papo.partnerportal.career;

import at.papo.partnerportal.commission.LedgerDtos.MovementList;
import at.papo.partnerportal.commission.LedgerService;
import at.papo.partnerportal.security.CurrentPartner;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

import java.time.LocalDate;

// Partner's own level and movements (design D9); scoped via CurrentPartner, never a client id.
@Path("/api/partner")
@RolesAllowed("partner")
@Produces(MediaType.APPLICATION_JSON)
public class PartnerCareerResource {

    @Inject
    CurrentPartner currentPartner;

    @Inject
    CareerService careerService;

    @Inject
    LedgerService ledgerService;

    @GET
    @Path("/career")
    public CareerDtos.PartnerCareerDto career() {
        return careerService.partnerView(currentPartner.resolve());
    }

    @GET
    @Path("/commission-movements")
    public MovementList movements(@QueryParam("from") LocalDate from, @QueryParam("to") LocalDate to) {
        return ledgerService.partnerMovements(currentPartner.resolve(), from, to);
    }
}
