package at.papo.partnerportal.customer;

import at.papo.partnerportal.partner.Salutation;

// Naming rules of customer-management "Customer display name", shared by Kunde and the order
// snapshot (snapshot-order-addresses D1) so both always name a customer the same way.
public final class CustomerNames {

    private CustomerNames() {
    }

    // Company name for FIRMA, otherwise first and last name.
    public static String displayName(CustomerType type, String companyName, String firstName, String lastName) {
        if (type == CustomerType.FIRMA && companyName != null && !companyName.isBlank()) {
            return companyName.strip();
        }
        return join(firstName, lastName);
    }

    // "z. Hd. Frau Anna Huber" below the company name in address blocks; null for PRIVAT.
    public static String contactLine(CustomerType type, Salutation salutation, String firstName, String lastName) {
        if (type != CustomerType.FIRMA) {
            return null;
        }
        String person = join(salutation == null ? null : salutation.label, firstName, lastName);
        return person.isEmpty() ? null : "z. Hd. " + person;
    }

    // Non-blank parts, stripped and joined by one space.
    public static String join(String... parts) {
        StringBuilder text = new StringBuilder();
        for (String part : parts) {
            if (part != null && !part.isBlank()) {
                text.append(text.isEmpty() ? "" : " ").append(part.strip());
            }
        }
        return text.toString();
    }
}
