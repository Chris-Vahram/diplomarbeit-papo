package at.papo.partnerportal.career;

import at.papo.partnerportal.career.CareerDtos.LevelDto;
import at.papo.partnerportal.career.CareerDtos.LevelRequest;
import at.papo.partnerportal.career.CareerDtos.RateDto;
import at.papo.partnerportal.career.CareerDtos.RateRequest;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

@Path("/api/company/career-levels")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed("company")
public class CareerLevelResource {

    @Inject
    CareerService service;

    @GET
    public List<LevelDto> list() {
        return service.listLevels();
    }

    @POST
    public LevelDto create(LevelRequest request) {
        return service.create(request);
    }

    @PUT
    @Path("/{id}")
    public LevelDto update(@PathParam("id") Long id, LevelRequest request) {
        return service.update(id, request);
    }

    @DELETE
    @Path("/{id}")
    public void delete(@PathParam("id") Long id) {
        service.delete(id);
    }

    @GET
    @Path("/rates")
    public List<RateDto> rates() {
        return service.listRates();
    }

    @PUT
    @Path("/{levelId}/rates/{modelId}")
    public RateDto setRate(@PathParam("levelId") Long levelId, @PathParam("modelId") Long modelId,
            RateRequest request) {
        return service.setRate(levelId, modelId, request);
    }
}
