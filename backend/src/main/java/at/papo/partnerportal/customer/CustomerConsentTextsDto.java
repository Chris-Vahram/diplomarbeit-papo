package at.papo.partnerportal.customer;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.doi.LegalVersions;

// Texts behind the four checkboxes of a customer creation (customer-double-opt-in spec). A company
// text is null while the company has not maintained it (placeholder).
public record CustomerConsentTextsDto(
        String companyName,
        String authorizationText,
        String privacy,
        String withdrawal,
        String terms
) {
    static CustomerConsentTextsDto from(CompanyProfile company) {
        String name = company == null ? "PAPO Partnerportal" : company.businessName;
        return new CustomerConsentTextsDto(name, LegalVersions.authorizationText(name),
                blankToNull(company == null ? null : company.legalDatenschutz),
                blankToNull(company == null ? null : company.legalWiderruf),
                blankToNull(company == null ? null : company.legalAgb));
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text;
    }
}
