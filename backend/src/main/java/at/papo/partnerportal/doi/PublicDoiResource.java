package at.papo.partnerportal.doi;

import at.papo.partnerportal.shop.PublicShopEndpoint;
import jakarta.annotation.security.PermitAll;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.Map;

// Public DOI confirmation (customer-double-opt-in spec, design D3): no login and independent of
// the shop kill switch; the shop rate limit applies. Only POST, so prefetching the page or the
// link never confirms anything.
@Path("/api/public/doi")
@PermitAll
@PublicShopEndpoint
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PublicDoiResource {

    @Inject
    CustomerDoiService doiService;

    @POST
    @Path("/preview")
    public DoiPreviewDto preview(DoiTokenRequest request) {
        return doiService.preview(request == null ? null : request.token());
    }

    @POST
    @Path("/confirm")
    public Map<String, String> confirm(DoiTokenRequest request) {
        doiService.confirm(request == null ? null : request.token());
        return Map.of("message", "Vielen Dank, Ihre Registrierung ist bestätigt.");
    }
}
