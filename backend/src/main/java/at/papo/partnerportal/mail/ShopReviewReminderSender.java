package at.papo.partnerportal.mail;

import at.papo.partnerportal.shop.ShopSettings;
import io.quarkus.mailer.Mail;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

// Review reminder outbox; same send loop as the order and DOI mails.
@ApplicationScoped
public class ShopReviewReminderSender implements OutboxDelivery.Outbox<ShopReviewReminderEmail> {

    @Inject
    OutboxDelivery delivery;

    @ConfigProperty(name = "papo.public-base-url")
    String baseUrl;

    @Scheduled(every = "30s", delayed = "35s", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void run() {
        sendDue();
    }

    public void sendDue() {
        delivery.sendDue(this);
    }

    @Override
    public Class<ShopReviewReminderEmail> type() {
        return ShopReviewReminderEmail.class;
    }

    @Override
    public String label() {
        return "Prüf-Erinnerung";
    }

    // Still an entered recipient of switched-on reminders; otherwise the mail is skipped.
    @Override
    public String currentAddress(ShopReviewReminderEmail email) {
        ShopSettings settings = ShopSettings.forCompany(email.company);
        if (!settings.reminderEnabled || email.recipientAddress == null) {
            return null;
        }
        return settings.recipients().stream().filter(address -> address.equalsIgnoreCase(email.recipientAddress))
                .findFirst().map(address -> email.recipientAddress).orElse(null);
    }

    @Override
    public Mail render(ShopReviewReminderEmail email, String to, boolean redirected) {
        return ShopReviewReminderContent.build(email, to, redirected, baseUrl.replaceAll("/+$", ""));
    }
}
