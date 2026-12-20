package at.papo.partnerportal.mail;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.mail.OutboxEmail.Status;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

// Queues review reminder mails inside the reminder job's transaction (add-shop-change-review
// Decision 6); the existing outbox sends them.
@ApplicationScoped
public class ShopReviewReminderMailService {

    // One overdue review in the mail.
    public record Line(String partnerName, boolean fullReview, int workingDaysWaiting) {
    }

    @Inject
    MailConfig config;

    public void queue(CompanyProfile company, String address, List<Line> lines) {
        String recipient = OrderEmailService.normalize(address);
        ShopReviewReminderEmail email = new ShopReviewReminderEmail();
        email.company = company;
        email.deliveryMode = config.deliveryMode();
        email.redirectTo = config.redirectTarget();
        if (recipient == null) {
            email.status = Status.SKIPPED;
            email.skipReason = "NO_RECIPIENT";
        } else if (!config.enabled()) {
            email.status = Status.SKIPPED;
            email.skipReason = "DISABLED";
        } else if (!OrderEmailService.isValid(recipient)) {
            email.status = Status.SKIPPED;
            email.skipReason = "INVALID_ADDRESS";
        } else {
            email.status = Status.PENDING;
            email.recipientAddress = recipient;
            email.lines = lines.stream()
                    .map(line -> clean(line.partnerName()) + "\t" + (line.fullReview() ? "Vollprüfung" : "Änderung")
                            + "\t" + line.workingDaysWaiting())
                    .collect(Collectors.joining("\n"));
            email.nextAttemptAt = Instant.now();
        }
        email.persist();
    }

    private static String clean(String value) {
        return value == null ? "" : value.replaceAll("[\\t\\n\\r]+", " ").strip();
    }
}
