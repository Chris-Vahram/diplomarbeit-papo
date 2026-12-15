package at.papo.partnerportal.customer;

// Sprache of a portal customer (add-customer-master-data D1): stored and shown only,
// mails and pages stay German.
public enum CustomerLanguage {
    DE("Deutsch"), EN("Englisch");

    public final String label;

    CustomerLanguage(String label) {
        this.label = label;
    }
}
