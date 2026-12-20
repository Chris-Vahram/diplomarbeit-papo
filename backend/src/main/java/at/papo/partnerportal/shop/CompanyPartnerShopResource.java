package at.papo.partnerportal.shop;

import at.papo.partnerportal.partner.PartnerService;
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
import jakarta.ws.rs.core.MediaType;

import java.util.List;

// Company manages each partner's shop: enablement and its revocation, identifier, takedown with
// reason and the review history. Release happens only by approving a submission (CompanyShopReviewResource).
@Path("/api/company/partners/{partnerId}/shop")
@RolesAllowed("company")
@Produces(MediaType.APPLICATION_JSON)
public class CompanyPartnerShopResource {

    @Inject
    PartnerService partnerService;

    @Inject
    PartnerShopService shopService;

    @Inject
    ShopReviewService reviewService;

    @GET
    public PartnerShopDto get(@PathParam("partnerId") Long partnerId) {
        return shopService.companyView(partnerService.findOrThrow(partnerId));
    }

    // "Webshop freischalten" with the confirmed identifier; also re-enables a revoked shop.
    @POST
    @Path("/enable")
    @Consumes(MediaType.APPLICATION_JSON)
    public PartnerShopDto enable(@PathParam("partnerId") Long partnerId, ShopEnableRequests.Enable request) {
        return shopService.enable(partnerService.findOrThrow(partnerId), request == null ? null : request.kennung());
    }

    // "Freischaltung zurücknehmen": independent of the takedown with reason.
    @POST
    @Path("/revoke")
    public PartnerShopDto revoke(@PathParam("partnerId") Long partnerId) {
        return shopService.revoke(partnerService.findOrThrow(partnerId));
    }

    @PUT
    @Path("/kennung")
    @Consumes(MediaType.APPLICATION_JSON)
    public PartnerShopDto changeKennung(@PathParam("partnerId") Long partnerId, @Valid ShopKennungRequest request) {
        return shopService.changeKennung(partnerService.findOrThrow(partnerId), request.kennung());
    }

    // Review audit log of this shop, newest first (shop-change-review "Review audit log").
    @GET
    @Path("/history")
    public List<ShopReviewDtos.Event> history(@PathParam("partnerId") Long partnerId) {
        return shopService.find(partnerService.findOrThrow(partnerId)).map(reviewService::history).orElse(List.of());
    }

    @POST
    @Path("/takedown")
    @Consumes(MediaType.APPLICATION_JSON)
    public PartnerShopDto takeOffline(@PathParam("partnerId") Long partnerId, @Valid ShopTakedownRequest request) {
        return shopService.takeOffline(partnerService.findOrThrow(partnerId), request.reason());
    }
}
