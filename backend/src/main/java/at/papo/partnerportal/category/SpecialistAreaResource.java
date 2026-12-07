package at.papo.partnerportal.category;

import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

@Path("/api/company/specialist-areas")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed("company")
public class SpecialistAreaResource {

    @Inject
    SpecialistAreaService service;

    @GET
    public List<SpecialistAreaDto> list() {
        return service.list();
    }

    @POST
    public SpecialistAreaDto create(SpecialistAreaRequest request) {
        return service.create(request);
    }

    @PUT
    @Path("/{id}")
    public SpecialistAreaDto update(@PathParam("id") Long id, SpecialistAreaRequest request) {
        return service.update(id, request);
    }
}
