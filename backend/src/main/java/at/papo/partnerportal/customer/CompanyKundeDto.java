package at.papo.partnerportal.customer;

import at.papo.partnerportal.partner.Partner;

import java.time.LocalDate;

// Row of the company end-customer overview (company-endcustomer-overview D3): the partner view
// of the customer plus its owning partner.
public record CompanyKundeDto(
        KundeDto customer,
        Long partnerId,
        String partnerName,
        String partnerNumber,
        boolean partnerActive
) {
    public static CompanyKundeDto from(Kunde kunde, LocalDate lastOrderDate) {
        Partner partner = kunde.ownerPartner;
        return new CompanyKundeDto(KundeDto.from(kunde, lastOrderDate), partner.id, partner.displayName(),
                partner.partnerNumber, partner.active);
    }
}
