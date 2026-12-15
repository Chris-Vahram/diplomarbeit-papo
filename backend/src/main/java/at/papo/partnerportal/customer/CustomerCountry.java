package at.papo.partnerportal.customer;

// Country selection of portal customer addresses (add-customer-master-data D2): stored as ISO
// code inside the shared Address. Shop customers and unclear legacy rows keep free text.
public enum CustomerCountry {
    AT("Österreich"), DE("Deutschland");

    public final String label;

    CustomerCountry(String label) {
        this.label = label;
    }

    public static boolean isValid(String code) {
        return "AT".equals(code) || "DE".equals(code);
    }

    // Name for a stored value; any other value is returned unchanged.
    public static String label(String value) {
        return isValid(value) ? valueOf(value).label : value;
    }
}
