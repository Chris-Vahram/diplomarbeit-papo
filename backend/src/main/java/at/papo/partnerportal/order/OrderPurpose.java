package at.papo.partnerportal.order;

// What an order is for (partner-own-order D3), independent of where it was entered (OrderOrigin):
// for an end customer or the partner's own use ("Eigenbestellung").
public enum OrderPurpose {
    CUSTOMER,
    OWN
}
