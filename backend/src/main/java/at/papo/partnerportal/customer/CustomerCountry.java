package at.papo.partnerportal.customer;

// Country selection of portal customer addresses (add-customer-master-data D2): stored as ISO
// code inside the shared Address; the shop uses the same selection since snapshot-order-addresses
// D6. Unclear legacy rows keep their text.
public enum CustomerCountry {
    AT("Österreich"), DE("Deutschland");

    public final String label;

    CustomerCountry(String label) {
        this.label = label;
    }

    public static boolean isValid(String code) {
        return "AT".equals(code) || "DE".equals(code);
    }

    public static final String INVALID_MESSAGE = "Bitte ein gültiges Land wählen.";

    // Code for a shop input (snapshot-order-addresses D6): the code itself or, for pages opened
    // before the selection, the German name; null for anything else.
    public static String parse(String value) {
        if (value == null) {
            return null;
        }
        String text = value.strip();
        for (CustomerCountry country : values()) {
            if (country.name().equalsIgnoreCase(text) || country.label.equalsIgnoreCase(text)) {
                return country.name();
            }
        }
        return null;
    }

    // Name for a stored value; any other value is returned unchanged.
    public static String label(String value) {
        return isValid(value) ? valueOf(value).label : value;
    }
}
