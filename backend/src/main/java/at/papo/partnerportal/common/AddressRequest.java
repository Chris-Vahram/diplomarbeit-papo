package at.papo.partnerportal.common;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddressRequest(
        @NotBlank(message = "Straße und Hausnummer ist erforderlich.")
        @Size(max = 255, message = "Straße und Hausnummer darf höchstens 255 Zeichen lang sein.") String street,
        @NotBlank(message = "Postleitzahl ist erforderlich.") String postalCode,
        @NotBlank(message = "Ort ist erforderlich.") String city,
        @NotBlank(message = "Land ist erforderlich.") String country
) {
    public Address toEntity() {
        return new Address(street.strip(), postalCode, city, country);
    }

    public static AddressRequest from(Address address) {
        if (address == null) {
            return null;
        }
        return new AddressRequest(address.street, address.postalCode, address.city, address.country);
    }
}
