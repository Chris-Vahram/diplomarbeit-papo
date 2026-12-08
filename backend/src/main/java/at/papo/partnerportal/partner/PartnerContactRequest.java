package at.papo.partnerportal.partner;

import at.papo.partnerportal.common.AddressRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;

// Partner self-edit: contact data only. No name fields (company master data since
// extend-partner-master-data), partnerNumber, commissionPercent or active (FR-08).
public record PartnerContactRequest(
        @NotNull(message = "Adresse ist erforderlich.") @Valid AddressRequest address,
        @Email(message = "E-Mail-Adresse ist ungültig.") @Size(max = 254, message = "E-Mail-Adresse ist zu lang.") String email,
        String phone
) {
}
