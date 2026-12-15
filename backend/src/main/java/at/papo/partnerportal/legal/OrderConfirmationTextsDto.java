package at.papo.partnerportal.legal;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.doi.LegalVersions;

// Wording and versions shown above „Bestellung aufgeben“ (order-confirmation-with-legal-consent D7).
// The frontend shows the texts verbatim, so code is the only source for wording and version.
public record OrderConfirmationTextsDto(
        String noticeText,
        String foreignAddressText,
        String withdrawalText,
        String termsText,
        String noticeTextVersion,
        String placeholderNotice,
        LegalTextRef terms,
        LegalTextRef withdrawal
) {
    // A company text with its version; text is null and placeholder true while it is not maintained.
    public record LegalTextRef(String version, String text, boolean placeholder) {
        static LegalTextRef of(String text) {
            String version = LegalVersions.of(text);
            boolean placeholder = LegalVersions.PLACEHOLDER.equals(version);
            return new LegalTextRef(version, placeholder ? null : text, placeholder);
        }
    }

    static OrderConfirmationTextsDto from(CompanyProfile company) {
        return new OrderConfirmationTextsDto(LegalVersions.ORDER_NOTICE_TEXT, LegalVersions.ORDER_FOREIGN_ADDRESS_TEXT,
                LegalVersions.ORDER_WITHDRAWAL_TEXT, LegalVersions.ORDER_TERMS_TEXT,
                LegalVersions.ORDER_NOTICE_TEXT_VERSION, LegalVersions.PLACEHOLDER_NOTICE,
                LegalTextRef.of(company == null ? null : company.legalAgb),
                LegalTextRef.of(company == null ? null : company.legalWiderruf));
    }
}
