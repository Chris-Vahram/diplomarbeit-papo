package at.papo.partnerportal.customer;

import at.papo.partnerportal.security.CurrentCompany;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.util.List;

// Company end-customer overview (company-customer-management spec): all customers of the own
// partners, read and correct only. No create, delete or reassignment (deviation A-11).
@Path("/api/company/customers")
@RolesAllowed("company")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CompanyCustomerResource {

    @Inject
    CurrentCompany currentCompany;

    @Inject
    KundeService kundeService;

    @Inject
    JsonWebToken jwt;

    @GET
    public List<CompanyKundeDto> list() {
        return kundeService.listForCompany(currentCompany.resolve());
    }

    @GET
    @Path("/{id}")
    public CompanyKundeDetailDto detail(@PathParam("id") Long id) {
        return kundeService.detailForCompany(currentCompany.resolve(), id);
    }

    @PUT
    @Path("/{id}")
    public CompanyKundeDetailDto update(@PathParam("id") Long id, @Valid KundeRequest request) {
        return kundeService.updateForCompany(currentCompany.resolve(), id, request, jwt.getSubject());
    }
}
