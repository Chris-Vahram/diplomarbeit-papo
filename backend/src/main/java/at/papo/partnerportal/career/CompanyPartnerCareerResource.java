package at.papo.partnerportal.career;

import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

@Path("/api/company/partners/{partnerId}/career-level")
@RolesAllowed("company")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CompanyPartnerCareerResource {

    @Inject
    CareerService service;

    @PUT
    public CareerDtos.LevelChangeDto change(@PathParam("partnerId") Long partnerId,
            CareerDtos.LevelChangeRequest request) {
        return service.changeManually(partnerId, request);
    }

    @GET
    @Path("/history")
    public List<CareerDtos.LevelChangeDto> history(@PathParam("partnerId") Long partnerId) {
        return service.history(partnerId);
    }
}
