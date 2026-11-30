package at.papo.partnerportal.mail;

import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.mail.CustomerEmail.RecipientRole;
import at.papo.partnerportal.mail.CustomerEmail.Type;
import at.papo.partnerportal.mail.OutboxEmail.Status;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Instant;

// Queues the DOI mails inside the caller's DOI transaction (add-customer-double-opt-in D4).
@ApplicationScoped
public class CustomerEmailService {

    @Inject
    MailConfig config;

    public void queue(Kunde kunde, Type type, String linkToken, Instant linkExpiresAt) {
        RecipientRole role = type == Type.DOI_REQUEST || type == Type.DOI_REMINDER
                ? RecipientRole.CUSTOMER : RecipientRole.PARTNER;
        String address = OrderEmailService.normalize(currentAddress(kunde, role));
        CustomerEmail email = new CustomerEmail();
        email.kunde = kunde;
        email.type = type;
        email.recipientRole = role;
        email.linkExpiresAt = linkExpiresAt;
        email.deliveryMode = config.deliveryMode();
        email.redirectTo = config.redirectTarget();
        if (address == null) {
            email.status = Status.SKIPPED;
            email.skipReason = "NO_RECIPIENT";
        } else if (!config.enabled()) {
            email.status = Status.SKIPPED;
            email.skipReason = "DISABLED";
        } else if (!OrderEmailService.isValid(address)) {
            email.status = Status.SKIPPED;
            email.skipReason = "INVALID_ADDRESS";
        } else {
            email.status = Status.PENDING;
            email.recipientAddress = address;
            email.linkToken = linkToken;
            email.nextAttemptAt = Instant.now();
        }
        email.persist();
    }

    // A new link replaces the old one: unsent mails with an older link are not sent any more.
    public void supersedeLinks(Kunde kunde) {
        CustomerEmail.update("status = ?1, skipReason = 'SUPERSEDED', linkToken = null, recipientAddress = null, "
                        + "claimedAt = null where kunde = ?2 and linkToken is not null and status = ?3",
                Status.SKIPPED, kunde, Status.PENDING);
    }

    public void deleteFor(Kunde kunde) {
        CustomerEmail.delete("kunde", kunde);
    }

    static String currentAddress(Kunde kunde, RecipientRole role) {
        if (kunde == null) {
            return null;
        }
        return role == RecipientRole.CUSTOMER ? kunde.email : kunde.ownerPartner.email;
    }
}
