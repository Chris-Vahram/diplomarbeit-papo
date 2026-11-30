package at.papo.partnerportal.doi;

// What the public confirmation page shows before the click: no end-customer data.
// privacyText is null while the company has not maintained its privacy policy.
public record DoiPreviewDto(String companyName, String partnerName, String privacyText) {
}
