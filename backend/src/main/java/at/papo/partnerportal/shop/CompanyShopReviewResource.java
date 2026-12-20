package at.papo.partnerportal.shop;

import at.papo.partnerportal.security.CurrentActor;
import at.papo.partnerportal.security.CurrentCompany;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;

// "Shop-Prüfungen" of the calling company (shop-change-review spec); reviews of other
// companies are answered like unknown ones (404).
@Path("/api/company/shop-reviews")
@RolesAllowed("company")
@Produces(MediaType.APPLICATION_JSON)
public class CompanyShopReviewResource {

    // snapshotId: the submission the company looked at (detail.snapshotId).
    public record Decision(Long snapshotId, String reason) {
    }

    @Inject
    CurrentCompany currentCompany;

    @Inject
    CurrentActor currentActor;

    @Inject
    ShopReviewService reviewService;

    @Inject
    ShopAssetService assetService;

    @GET
    public List<ShopReviewDtos.ListItem> list() {
        return reviewService.list(currentCompany.resolve());
    }

    // Navigation and partner-management counter.
    @GET
    @Path("/count")
    public long count() {
        return reviewService.count(currentCompany.resolve());
    }

    @GET
    @Path("/{id}")
    public ShopReviewDtos.Detail detail(@PathParam("id") Long id) {
        return reviewService.detail(currentCompany.resolve(), id);
    }

    @POST
    @Path("/{id}/approve")
    @Consumes(MediaType.APPLICATION_JSON)
    public void approve(@PathParam("id") Long id, Decision decision) {
        reviewService.approve(currentCompany.resolve(), id, decision == null ? null : decision.snapshotId(),
                currentActor.name());
    }

    @POST
    @Path("/{id}/reject")
    @Consumes(MediaType.APPLICATION_JSON)
    public void reject(@PathParam("id") Long id, Decision decision) {
        reviewService.reject(currentCompany.resolve(), id, decision == null ? null : decision.snapshotId(),
                decision == null ? null : decision.reason(), currentActor.name());
    }

    // Images of the reviewed shop for the preview; only assets of that shop.
    @GET
    @Path("/{id}/assets/{assetId}")
    @Produces(MediaType.WILDCARD)
    public Response asset(@PathParam("id") Long id, @PathParam("assetId") long assetId) {
        ShopAsset asset = assetService.reviewAsset(reviewService.shop(currentCompany.resolve(), id), assetId);
        return Response.ok(asset.data)
                .type(asset.contentType)
                .header("Cache-Control", "private, max-age=300")
                .header("X-Content-Type-Options", "nosniff")
                .build();
    }
}
