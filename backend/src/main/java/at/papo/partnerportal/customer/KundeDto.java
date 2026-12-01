package at.papo.partnerportal.customer;

import at.papo.partnerportal.common.AddressRequest;
import at.papo.partnerportal.doi.CustomerDoiService;

import java.time.Instant;
import java.time.LocalDate;

// doiDeadline is the end of the current link; reminderPossibleUntil is set while an expired
// customer may still get its one reminder. dataIncomplete marks a confirmed customer whose
// address was removed by the expiry and must be entered again.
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
        boolean dataIncomplete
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
                kunde.doiStatus == DoiStatus.BESTAETIGT && kunde.address == null);
    }
}
