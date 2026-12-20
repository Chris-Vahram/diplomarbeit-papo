package at.papo.partnerportal.partner;

import at.papo.partnerportal.common.AddressRequest;


public record PartnerDto(
        Long id,
        String partnerNumber,
        String name,
        AddressRequest address,
        String email,
        String phone,
        boolean active
) {
    public static PartnerDto from(Partner partner) {
        return new PartnerDto(partner.id, partner.partnerNumber, partner.displayName(), AddressRequest.from(partner.address),
                partner.email, partner.phone, partner.active);
    }
}
