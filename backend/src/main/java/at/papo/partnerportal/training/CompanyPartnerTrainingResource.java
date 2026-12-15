package at.papo.partnerportal.training;

import at.papo.partnerportal.training.PartnerTrainingService.EventDto;
import at.papo.partnerportal.training.PartnerTrainingService.EventRequest;
import at.papo.partnerportal.training.PartnerTrainingService.Matrix;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/api/company/partners/{partnerId}/training")
@RolesAllowed("company")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CompanyPartnerTrainingResource {

    @Inject
    PartnerTrainingService service;

    @GET
    public Matrix matrix(@PathParam("partnerId") Long partnerId) {
        return service.matrix(partnerId);
    }

    @POST
    @Path("/events")
    public EventDto record(@PathParam("partnerId") Long partnerId, EventRequest request) {
        return service.record(partnerId, request);
    }

    @DELETE
    @Path("/events/{eventId}")
    public void delete(@PathParam("partnerId") Long partnerId, @PathParam("eventId") Long eventId) {
        service.delete(partnerId, eventId);
    }
}
