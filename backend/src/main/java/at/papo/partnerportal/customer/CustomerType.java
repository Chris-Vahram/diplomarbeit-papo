package at.papo.partnerportal.customer;

// Kundentyp (add-customer-master-data D1); shop customers are always PRIVAT.
public enum CustomerType {
    PRIVAT("Privat"), FIRMA("Firma");

    public final String label;

    CustomerType(String label) {
        this.label = label;
    }
}
