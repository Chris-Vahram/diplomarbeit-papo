package at.papo.partnerportal.shop;

import at.papo.partnerportal.security.CurrentActor;
import at.papo.partnerportal.security.CurrentCompany;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

// "Shop-Einstellungen" of the calling company only (shop-settings spec).
@Path("/api/company/shop-settings")
@RolesAllowed("company")
@Produces(MediaType.APPLICATION_JSON)
public class ShopSettingsResource {

    @Inject
    CurrentCompany currentCompany;

    @Inject
    CurrentActor currentActor;

    @Inject
    ShopSettingsService settingsService;

    @GET
    public ShopSettingsDto get() {
        return settingsService.get(currentCompany.resolve());
    }

    @PUT
    @Consumes(MediaType.APPLICATION_JSON)
    public ShopSettingsDto save(ShopSettingsDto.Update request) {
        return settingsService.save(currentCompany.resolve(), request, currentActor.name());
    }
}
