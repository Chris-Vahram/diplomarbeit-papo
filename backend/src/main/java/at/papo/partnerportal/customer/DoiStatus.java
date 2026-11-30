package at.papo.partnerportal.customer;

// DOI status of a portal end customer (customer-double-opt-in spec). GELOESCHT exists only in the
// deletion log, the customer row itself is removed.
public enum DoiStatus {
    OFFEN,
    BESTAETIGT,
    ABGELAUFEN
}
