package at.papo.partnerportal.training;

import at.papo.partnerportal.partner.PartnerTradeProofResource;
import at.papo.partnerportal.training.CompanyInstructionService.AssignmentRequest;
import at.papo.partnerportal.training.CompanyInstructionService.CorrectionRequest;
import at.papo.partnerportal.training.CompanyInstructionService.Detail;
import at.papo.partnerportal.training.CompanyInstructionService.ReasonRequest;
import at.papo.partnerportal.training.CompanyInstructionService.Row;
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
import jakarta.ws.rs.core.Response;

import java.util.List;

@Path("/api/company/instructions")
@RolesAllowed("company")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CompanyInstructionResource {

    @Inject
    CompanyInstructionService service;

    @GET
    public List<Row> list() {
        return service.list();
    }

    @GET
    @Path("/{id}")
    public Detail detail(@PathParam("id") Long id) {
        return service.detail(id);
    }

    @GET
    @Path("/{id}/proof")
    @Produces(MediaType.WILDCARD)
    public Response proof(@PathParam("id") Long id) {
        return PartnerTradeProofResource.downloadResponse(service.proof(id));
    }

    @PUT
    @Path("/{id}/assignment")
    public Detail assign(@PathParam("id") Long id, AssignmentRequest request) {
        return service.assign(id, request);
    }

    @POST
    @Path("/{id}/closure")
    public Detail close(@PathParam("id") Long id, ReasonRequest request) {
        return service.close(id, request);
    }

    @POST
    @Path("/{id}/correction")
    public Detail correct(@PathParam("id") Long id, CorrectionRequest request) {
        return service.correct(id, request);
    }

    @POST
    @Path("/{id}/emails/{emailId}/retry")
    public Detail retryEmail(@PathParam("id") Long id, @PathParam("emailId") Long emailId) {
        return service.retryEmail(id, emailId);
    }
}
