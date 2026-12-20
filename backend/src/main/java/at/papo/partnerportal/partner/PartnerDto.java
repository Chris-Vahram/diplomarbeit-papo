package at.papo.partnerportal.partner;

import at.papo.partnerportal.common.AddressRequest;


public record PartnerDto(
        Long id,
        String partnerNumber,
        String name,
        AddressRequest address,
        String email,
        String phone,
        boolean active,
        // Partner's own view only: webshop enabled by the company (add-shop-enablement), drives
        // the webshop navigation.
        boolean shopEnabled
) {
    public static PartnerDto from(Partner partner) {
        return new PartnerDto(partner.id, partner.partnerNumber, partner.displayName(), AddressRequest.from(partner.address),
                partner.email, partner.phone, partner.active, false);
    }

    public PartnerDto withShopEnabled(boolean enabled) {
        return new PartnerDto(id, partnerNumber, name, address, email, phone, active, enabled);
    }
}
