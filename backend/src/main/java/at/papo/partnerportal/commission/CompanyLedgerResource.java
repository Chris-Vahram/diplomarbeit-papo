package at.papo.partnerportal.commission;

import at.papo.partnerportal.commission.LedgerDtos.CorrectionRequest;
import at.papo.partnerportal.commission.LedgerDtos.MovementDto;
import at.papo.partnerportal.commission.LedgerDtos.MovementList;
import at.papo.partnerportal.commission.LedgerDtos.PoolDto;
import at.papo.partnerportal.commission.LedgerDtos.PoolRequest;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

import java.time.LocalDate;

// Company side of the ledger. There is deliberately no PUT or DELETE: movements are append-only.
@Path("/api/company")
@RolesAllowed("company")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CompanyLedgerResource {

    @Inject
    LedgerService service;

    @GET
    @Path("/commission-movements")
    public MovementList movements(@QueryParam("partnerId") Long partnerId, @QueryParam("from") LocalDate from,
            @QueryParam("to") LocalDate to, @QueryParam("kind") String kind) {
        return service.companyMovements(partnerId, from, to, kind);
    }

    @POST
    @Path("/commission-movements/corrections")
    public MovementDto correct(CorrectionRequest request) {
        return service.bookCorrection(request);
    }

    @GET
    @Path("/bonus-pool")
    public PoolDto pool(@QueryParam("kind") String kind) {
        return service.pool(kind);
    }

    @POST
    @Path("/bonus-pool")
    public MovementDto bookPool(PoolRequest request) {
        return service.bookPool(request);
    }
}
