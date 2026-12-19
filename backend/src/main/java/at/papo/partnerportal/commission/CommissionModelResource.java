package at.papo.partnerportal.commission;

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

@Path("/api/company/commission-models")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed("company")
public class CommissionModelResource {

    @Inject
    CommissionModelService service;

    @GET
    public List<CommissionModelDto> list() {
        return service.list();
    }

    @POST
    public CommissionModelDto create(CommissionModelRequest request) {
        return service.create(request);
    }

    @PUT
    @Path("/{id}")
    public CommissionModelDto update(@PathParam("id") Long id, CommissionModelRequest request) {
        return service.update(id, request);
    }
}
