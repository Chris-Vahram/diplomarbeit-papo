package at.papo.partnerportal.partner;

import at.papo.partnerportal.business.BusinessTaxIdentifierDto;
import at.papo.partnerportal.common.AddressRequest;


public record CompanyPartnerDto(
        Long id,
        String partnerNumber,
        // name = display name; the separate fields feed the company partner form.
        String name,
        String companyName,
        Salutation salutation,
        String titlePrefix,
        String firstName,
        String lastName,
        String titleSuffix,
        AddressRequest address,
        String email,
        String phone,
        String internalNote,
        Long careerLevelId,
        String careerLevelName,
        boolean active,
        BusinessTaxIdentifierDto taxIdentifier,
        PartnerTradeProofDto tradeProof
) {
    public static CompanyPartnerDto from(Partner partner) {
        PartnerTradeProof proof = PartnerTradeProof.find("partner.id", partner.id).firstResult();
        return from(partner, PartnerTradeProofDto.from(proof));
    }

    public static CompanyPartnerDto from(Partner partner, PartnerTradeProofDto tradeProof) {
        return new CompanyPartnerDto(partner.id, partner.partnerNumber, partner.displayName(),
                partner.companyName, partner.salutation, partner.titlePrefix, partner.firstName,
                partner.lastName, partner.titleSuffix,
                AddressRequest.from(partner.address), partner.email, partner.phone,
                partner.internalNote,
                partner.careerLevel == null ? null : partner.careerLevel.id,
                partner.careerLevel == null ? null : partner.careerLevel.name, partner.active,
                BusinessTaxIdentifierDto.from(partner.taxIdentifier),
                tradeProof);
    }
}
