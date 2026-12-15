package at.papo.partnerportal.customer;

import at.papo.partnerportal.common.AddressRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Bean validation covers what holds for portal and shop customers (last name, address, e-mail);
// the further portal fields of add-customer-master-data are checked by KundeService.validatePortal
// (design D3). authorization carries the four checkboxes of a creation and is ignored on updates;
// shop checkouts build this record themselves without it. deliveryAddress null = same as billing.
public record KundeRequest(
        @NotBlank(message = "Nachname ist erforderlich.") String lastName,
        @NotNull(message = "Adresse ist erforderlich.") @Valid AddressRequest address,
        String firstName,
        @NotBlank(message = "E-Mail-Adresse ist erforderlich.")
        @Email(message = "E-Mail-Adresse ist ungültig.") @Size(max = 254, message = "E-Mail-Adresse ist zu lang.") String email,
        String phone,
        CustomerAuthorizationRequest authorization,
        CustomerType customerType,
        @Size(max = 255, message = "Firmenname darf höchstens 255 Zeichen lang sein.") String companyName,
        String salutation,
        CustomerLanguage language,
        AddressRequest deliveryAddress
) {
    // Shop checkout: a private customer without the portal-only fields.
    public KundeRequest(String lastName, AddressRequest address, String firstName, String email, String phone) {
        this(lastName, address, firstName, email, phone, null, CustomerType.PRIVAT, null, null, null, null);
    }
}
