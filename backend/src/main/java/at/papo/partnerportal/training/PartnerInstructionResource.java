package at.papo.partnerportal.training;

import at.papo.partnerportal.partner.PartnerTradeProofResource;
import at.papo.partnerportal.training.PartnerInstructionService.AcceptanceRequest;
import at.papo.partnerportal.training.PartnerInstructionService.Confirmation;
import at.papo.partnerportal.training.PartnerInstructionService.Detail;
import at.papo.partnerportal.training.PartnerInstructionService.Row;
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
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.multipart.FileUpload;

import java.io.IOException;
import java.util.List;

@Path("/api/partner/instructions")
@RolesAllowed("partner")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PartnerInstructionResource {

    @Inject
    PartnerInstructionService service;

    @GET
    public List<Row> list() {
        return service.list();
    }

    @GET
    @Path("/{id}")
    public Detail detail(@PathParam("id") Long id) {
        return service.detail(id);
    }

    @PUT
    @Path("/{id}/acceptance")
    public Detail accept(@PathParam("id") Long id, AcceptanceRequest request) {
        return service.accept(id, request);
    }

    // The file is read, checked and hashed before the service takes the company lock.
    @POST
    @Path("/{id}/confirmation")
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    public Detail confirm(@PathParam("id") Long id, @RestForm("revision") String revision,
            @RestForm("proofType") String proofType, @RestForm("performedBy") String performedBy,
            @RestForm("performedOn") String performedOn, @RestForm("note") String note,
            @RestForm("confirmed") String confirmed, @RestForm("personalLogin") String personalLogin,
            @RestForm("file") FileUpload file) throws IOException {
        CompanyInstructionService.requireAvailable();
        byte[] data = file == null && !"PAPER".equals(proofType) ? null : PartnerTradeProofResource.readFile(file);
        return service.confirm(id, Confirmation.of(revision, proofType, performedBy, performedOn, note, confirmed,
                personalLogin, data, file == null ? null : file.fileName(), file == null ? null : file.contentType()));
    }

    @GET
    @Path("/{id}/proof")
    @Produces(MediaType.WILDCARD)
    public Response proof(@PathParam("id") Long id) {
        return PartnerTradeProofResource.downloadResponse(service.proof(id));
    }
}
