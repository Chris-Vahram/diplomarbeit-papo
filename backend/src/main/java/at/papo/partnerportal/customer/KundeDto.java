package at.papo.partnerportal.customer;

import at.papo.partnerportal.common.AddressRequest;
import at.papo.partnerportal.doi.CustomerDoiService;
import at.papo.partnerportal.legal.OrderConfirmation;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

// doiDeadline is the end of the current link; reminderPossibleUntil is set while an expired
// customer may still get its one reminder. dataIncomplete marks a confirmed customer whose
// address was removed by the expiry and must be entered again (blocks ordering).
// missingFields names master data a confirmed legacy portal customer lacks (hint only,
// add-customer-master-data D6).
public record KundeDto(
        Long id,
        String lastName,
        String firstName,
        AddressRequest address,
        String email,
        String phone,
        LocalDate lastOrderDate,
        KundeOrigin origin,
        DoiStatus doiStatus,
        Instant doiDeadline,
        Instant doiConfirmedAt,
        boolean doiLegacy,
        Instant doiReminderSentAt,
        Instant reminderPossibleUntil,
        boolean dataIncomplete,
        String displayName,
        CustomerType customerType,
        String companyName,
        String salutation,
        CustomerLanguage language,
        AddressRequest deliveryAddress,
        Instant createdAt,
        List<String> missingFields,
        Instant lastChangedAt,
        OrderConfirmation.ActorRole lastChangedByRole
) {
    public static KundeDto from(Kunde kunde) {
        return from(kunde, null);
    }

    public static KundeDto from(Kunde kunde, LocalDate lastOrderDate) {
        boolean reminderPossible = kunde.doiStatus == DoiStatus.ABGELAUFEN && kunde.doiReminderSentAt == null
                && kunde.doiExpiredAt != null;
        return new KundeDto(kunde.id, kunde.lastName, kunde.firstName, AddressRequest.from(kunde.address),
                kunde.email, kunde.phone, lastOrderDate, kunde.origin, kunde.doiStatus, kunde.doiDeadline,
                kunde.doiConfirmedAt, kunde.doiLegacy, kunde.doiReminderSentAt,
                reminderPossible ? kunde.doiExpiredAt.plus(CustomerDoiService.REMINDER_WINDOW) : null,
                kunde.doiStatus == DoiStatus.BESTAETIGT && kunde.address == null,
                kunde.displayName(), kunde.customerType, kunde.companyName,
                kunde.salutation == null ? null : kunde.salutation.name(), kunde.language,
                AddressRequest.from(kunde.deliveryAddress), kunde.createdAt, missingFields(kunde),
                kunde.lastChangedAt, kunde.lastChangedByRole);
    }

    static List<String> missingFields(Kunde kunde) {
        List<String> missing = new ArrayList<>();
        if (kunde.origin == KundeOrigin.SELF) {
            return ownMissingFields(kunde);
        }
        if (kunde.origin != KundeOrigin.PORTAL || kunde.doiStatus != DoiStatus.BESTAETIGT) {
            return missing;
        }
        if (kunde.customerType == CustomerType.FIRMA && isBlank(kunde.companyName)) {
            missing.add("Firmenname");
        }
        if (kunde.salutation == null) {
            missing.add("Anrede");
        }
        if (isBlank(kunde.firstName)) {
            missing.add("Vorname");
        }
        if (isBlank(kunde.phone)) {
            missing.add("Telefon");
        }
        if (kunde.language == null) {
            missing.add("Sprache");
        }
        // A missing address is the blocking state dataIncomplete, not part of this hint.
        if (kunde.address != null && !CustomerCountry.isValid(kunde.address.country)) {
            missing.add("Land");
        }
        return missing;
    }

    // Own customer (partner-own-order): what blocks an own order, shown as "Stammdaten ergänzen".
    private static List<String> ownMissingFields(Kunde kunde) {
        List<String> missing = new ArrayList<>();
        if (isBlank(kunde.email)) {
            missing.add("E-Mail");
        }
        if (isBlank(kunde.phone)) {
            missing.add("Telefon");
        }
        if (kunde.address == null || isBlank(kunde.address.street) || isBlank(kunde.address.postalCode)
                || isBlank(kunde.address.city)) {
            missing.add("Rechnungsadresse");
        } else if (!CustomerCountry.isValid(kunde.address.country)) {
            missing.add("Land");
        }
        return missing;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
