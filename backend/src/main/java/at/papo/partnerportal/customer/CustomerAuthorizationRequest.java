package at.papo.partnerportal.customer;

// The four mandatory checkboxes of a customer creation (customer-double-opt-in spec). Checked in
// KundeService, because KundeRequest is also used for updates without checkboxes (design D11).
public record CustomerAuthorizationRequest(
        Boolean authorization,
        Boolean privacy,
        Boolean withdrawal,
        Boolean terms
) {
    public boolean allConfirmed() {
        return Boolean.TRUE.equals(authorization) && Boolean.TRUE.equals(privacy)
                && Boolean.TRUE.equals(withdrawal) && Boolean.TRUE.equals(terms);
    }
}
