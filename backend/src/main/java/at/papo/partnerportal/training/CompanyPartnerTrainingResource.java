package at.papo.partnerportal.training;

import at.papo.partnerportal.training.PartnerOwnershipService.EndRequest;
import at.papo.partnerportal.training.PartnerOwnershipService.OwnershipDto;
import at.papo.partnerportal.training.PartnerOwnershipService.RecordRequest;
import at.papo.partnerportal.training.PartnerTrainingService.EventDto;
import at.papo.partnerportal.training.PartnerTrainingService.EventRequest;
import at.papo.partnerportal.training.PartnerTrainingService.Matrix;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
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

@Path("/api/company/partners/{partnerId}/training")
@RolesAllowed("company")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CompanyPartnerTrainingResource {

    @Inject
    PartnerTrainingService service;

    @Inject
    PartnerOwnershipService ownerships;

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

    @GET
    @Path("/ownerships")
    public List<OwnershipDto> listOwnerships(@PathParam("partnerId") Long partnerId) {
        return ownerships.list(partnerId);
    }

    @POST
    @Path("/ownerships")
    public OwnershipDto recordOwnership(@PathParam("partnerId") Long partnerId,
            @NotNull @Valid RecordRequest request) {
        return ownerships.record(partnerId, request);
    }

    @PUT
    @Path("/ownerships/{ownershipId}/end")
    public OwnershipDto endOwnership(@PathParam("partnerId") Long partnerId,
            @PathParam("ownershipId") Long ownershipId, @NotNull @Valid EndRequest request) {
        return ownerships.end(partnerId, ownershipId, request);
    }
}
