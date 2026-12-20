package at.papo.partnerportal.partner;

import at.papo.partnerportal.security.CurrentPartner;
import at.papo.partnerportal.shop.PartnerShopService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

// Partner's own profile: limited self-edit of contact data only (FR-08).
// Scoped server-side via CurrentPartner — never trusts a client-supplied id.
@Path("/api/partner/profile")
@RolesAllowed("partner")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PartnerSelfResource {

    @Inject
    CurrentPartner currentPartner;

    @Inject
    PartnerService partnerService;

    @Inject
    PartnerShopService shopService;

    @GET
    public PartnerDto get() {
        Partner partner = currentPartner.resolve();
        return PartnerDto.from(partner).withShopEnabled(shopService.isEnabled(partner));
    }

    @PUT
    public PartnerDto update(@Valid PartnerContactRequest request) {
        Partner partner = currentPartner.resolve();
        return partnerService.updateOwnContactData(partner, request).withShopEnabled(shopService.isEnabled(partner));
    }
}
