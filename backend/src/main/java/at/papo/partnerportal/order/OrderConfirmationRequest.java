package at.papo.partnerportal.order;

// The three mandatory ticks before a portal order plus the AGB and Widerrufsbelehrung versions the
// client displayed (order-confirmation-with-legal-consent D1/D2). Checked in OrderService.
public record OrderConfirmationRequest(
        Boolean foreignAddress,
        Boolean withdrawal,
        Boolean terms,
        String termsVersion,
        String withdrawalVersion
) {
    public boolean allConfirmed() {
        return Boolean.TRUE.equals(foreignAddress) && Boolean.TRUE.equals(withdrawal) && Boolean.TRUE.equals(terms);
    }
}
