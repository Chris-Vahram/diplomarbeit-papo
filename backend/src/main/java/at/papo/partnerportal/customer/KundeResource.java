package at.papo.partnerportal.customer;

import at.papo.partnerportal.security.CurrentPartner;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.util.List;

// Partner-facing - a partner creates its own Kunden and selects confirmed ones while ordering
// (customer-management spec). The company sees and corrects the customers of its partners
// through CompanyCustomerResource (company-endcustomer-overview).
@Path("/api/partner/customers")
@RolesAllowed("partner")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class KundeResource {

    @Inject
    CurrentPartner currentPartner;

    @Inject
    KundeService kundeService;

    @Inject
    JsonWebToken jwt;

    @GET
    public List<KundeDto> list() {
        return kundeService.listForPartner(currentPartner.resolve());
    }

    @GET
    @Path("/consent-texts")
    public CustomerConsentTextsDto consentTexts() {
        return CustomerConsentTextsDto.from(currentPartner.resolve().company);
    }

    @POST
    public KundeDto create(@Valid KundeRequest request) {
        return kundeService.create(currentPartner.resolve(), request, jwt.getSubject());
    }

    @PUT
    @Path("/{id}")
    public KundeDto update(@PathParam("id") Long id, @Valid KundeRequest request) {
        return kundeService.update(currentPartner.resolve(), id, request, jwt.getSubject());
    }

    // Manual deletion, only for customers without orders (customer-management spec).
    @DELETE
    @Path("/{id}")
    @Consumes(MediaType.WILDCARD)
    public void delete(@PathParam("id") Long id) {
        kundeService.delete(currentPartner.resolve(), id);
    }

    // One reminder for an expired customer (customer-double-opt-in spec).
    @POST
    @Path("/{id}/reminder")
    @Consumes(MediaType.WILDCARD)
    public KundeDto reminder(@PathParam("id") Long id) {
        return kundeService.sendReminder(currentPartner.resolve(), id);
    }
}
