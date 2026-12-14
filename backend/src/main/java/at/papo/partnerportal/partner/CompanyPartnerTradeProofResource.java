package at.papo.partnerportal.partner;

import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.multipart.FileUpload;

import java.io.IOException;

@Path("/api/company/partners/{partnerId}/trade-proof")
@RolesAllowed("company")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CompanyPartnerTradeProofResource {

    @Inject
    PartnerService partnerService;

    @Inject
    PartnerTradeProofService proofService;

    @GET
    public PartnerTradeProofDto status(@PathParam("partnerId") Long partnerId) {
        return proofService.status(partnerService.findOrThrow(partnerId));
    }

    @POST
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    public PartnerTradeProofDto upload(@PathParam("partnerId") Long partnerId,
            @RestForm("expectedVersion") String expectedVersion,
            @RestForm("registerCountry") String country, @RestForm("registerType") String type,
            @RestForm("registerValue") String value, @RestForm("file") FileUpload file) throws IOException {
        Partner partner = partnerService.findOrThrow(partnerId);
        byte[] data = PartnerTradeProofResource.readFile(file);
        return proofService.replaceByCompany(partner, PartnerTradeProofResource.registerRequest(country, type, value),
                data, file.fileName(), file.contentType(), expectedVersion);
    }

    @GET
    @Path("/download")
    @Produces(MediaType.WILDCARD)
    public Response download(@PathParam("partnerId") Long partnerId, @QueryParam("version") String version) {
        return PartnerTradeProofResource.downloadResponse(
                proofService.download(partnerService.findOrThrow(partnerId), version));
    }

    @PUT
    @Path("/review")
    public PartnerTradeProofDto review(@PathParam("partnerId") Long partnerId,
            @Valid PartnerTradeProofReviewRequest request) {
        return proofService.review(partnerService.findOrThrow(partnerId), request);
    }
}
