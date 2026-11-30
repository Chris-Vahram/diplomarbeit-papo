package at.papo.partnerportal.customer;

import at.papo.partnerportal.common.AddressRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Mandatory: last name, address and e-mail (customer-management spec, add-customer-double-opt-in).
// authorization carries the four checkboxes of a creation and is ignored on updates; shop
// checkouts build this record themselves without it.
public record KundeRequest(
        @NotBlank(message = "Nachname ist erforderlich.") String lastName,
        @NotNull(message = "Adresse ist erforderlich.") @Valid AddressRequest address,
        String firstName,
        @NotBlank(message = "E-Mail-Adresse ist erforderlich.")
        @Email(message = "E-Mail-Adresse ist ungültig.") @Size(max = 254, message = "E-Mail-Adresse ist zu lang.") String email,
        String phone,
        CustomerAuthorizationRequest authorization
) {
    public KundeRequest(String lastName, AddressRequest address, String firstName, String email, String phone) {
        this(lastName, address, firstName, email, phone, null);
    }
}
