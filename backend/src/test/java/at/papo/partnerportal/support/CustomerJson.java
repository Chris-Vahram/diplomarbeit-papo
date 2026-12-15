package at.papo.partnerportal.support;

// Portal customer fields required since add-customer-master-data, for JSON request bodies.
public final class CustomerJson {

    public static final String ADDRESS = "{\"street\":\"Musterweg 3\",\"postalCode\":\"4020\","
            + "\"city\":\"Linz\",\"country\":\"AT\"}";
    // Everything except last name, e-mail, address and authorization; ends with a comma.
    public static final String MASTER = "\"customerType\":\"PRIVAT\",\"salutation\":\"FRAU\",\"firstName\":\"Eva\","
            + "\"phone\":\"0732 123456\",\"language\":\"DE\",";

    private CustomerJson() {
    }
}
