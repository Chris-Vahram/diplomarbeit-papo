package at.papo.partnerportal.customer;

// Where a Kunde was created (customer-management "Customer origin"): in the portal, by a shop order
// or as the partner's own customer "Eigenbedarf" (partner-own-order, mirrored from the partner).
public enum KundeOrigin {
    PORTAL,
    SHOP,
    SELF
}
