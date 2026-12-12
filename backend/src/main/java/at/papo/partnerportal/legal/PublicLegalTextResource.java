package at.papo.partnerportal.legal;

import at.papo.partnerportal.business.LegalText;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.doi.LegalVersions;
import at.papo.partnerportal.shop.PublicShopEndpoint;
import jakarta.annotation.security.PermitAll;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.Map;
import java.util.regex.Pattern;

// Public, read-only legal text versions (order-confirmation-with-legal-consent D6): no login,
// shop rate limit and noindex, independent of the shop kill switch. The texts are public anyway;
// the version hash reveals nothing.
@Path("/api/public/legal-texts")
@PermitAll
@PublicShopEndpoint
@Produces(MediaType.APPLICATION_JSON)
public class PublicLegalTextResource {

    static final String NOT_FOUND = "Diese Fassung wurde nicht gefunden.";
    static final Map<LegalText, String> TITLES = Map.of(
            LegalText.AGB, "AGB",
            LegalText.WIDERRUF, "Widerrufsbelehrung",
            LegalText.DATENSCHUTZ, "Datenschutzerklärung");
    private static final Pattern VERSION = Pattern.compile("[0-9a-f]{12}");

    @Inject
    LegalTextArchive archive;

    @GET
    @Path("/{kind}/{version}")
    public PublicLegalTextDto get(@PathParam("kind") String segment, @PathParam("version") String version) {
        LegalText kind = LegalText.bySegment(segment).filter(TITLES::containsKey)
                .orElseThrow(() -> new ApiException(404, NOT_FOUND));
        if (LegalVersions.PLACEHOLDER.equals(version)) {
            return new PublicLegalTextDto(kind.segment, TITLES.get(kind), version, null, null, true);
        }
        if (!VERSION.matcher(version).matches()) {
            throw new ApiException(404, NOT_FOUND);
        }
        LegalTextVersion stored = archive.find(kind, version).orElseThrow(() -> new ApiException(404, NOT_FOUND));
        return new PublicLegalTextDto(kind.segment, TITLES.get(kind), version, stored.text, stored.firstSeenAt, false);
    }
}
