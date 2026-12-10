package at.papo.partnerportal.common;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddressRequest(
        @NotBlank(message = "Straße und Hausnummer ist erforderlich.")
        @Size(max = 255, message = "Straße und Hausnummer darf höchstens 255 Zeichen lang sein.") String street,
        @NotBlank(message = "Postleitzahl ist erforderlich.") String postalCode,
        @NotBlank(message = "Ort ist erforderlich.") String city,
        @NotBlank(message = "Land ist erforderlich.") String country,
        // Legacy field of clients opened before the one-line street (rollout only); appended to street.
        String houseNumber
) {
    public AddressRequest(String street, String postalCode, String city, String country) {
        this(street, postalCode, city, country, null);
    }

    public Address toEntity() {
        return new Address(joinLegacyHouseNumber(street, houseNumber), postalCode, city, country);
    }

    public static String joinLegacyHouseNumber(String street, String houseNumber) {
        String line = street == null ? null : street.strip();
        return houseNumber == null || houseNumber.isBlank() || line == null ? line : line + " " + houseNumber.strip();
    }

    public static AddressRequest from(Address address) {
        if (address == null) {
            return null;
        }
        return new AddressRequest(address.street, address.postalCode, address.city, address.country);
    }
}
