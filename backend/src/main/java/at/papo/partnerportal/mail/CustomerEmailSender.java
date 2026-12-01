package at.papo.partnerportal.mail;

import io.quarkus.mailer.Mail;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

// DOI mail outbox (add-customer-double-opt-in D4); same send loop as the order mails.
@ApplicationScoped
public class CustomerEmailSender implements OutboxDelivery.Outbox<CustomerEmail> {

    @Inject
    OutboxDelivery delivery;

    // Public address of this deployment, used for the confirmation link.
    @ConfigProperty(name = "papo.public-base-url")
    String baseUrl;

    @Scheduled(every = "30s", delayed = "25s", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void run() {
        sendDue();
    }

    public void sendDue() {
        delivery.sendDue(this);
    }

    @Override
    public Class<CustomerEmail> type() {
        return CustomerEmail.class;
    }

    @Override
    public String label() {
        return "Kunden-E-Mail";
    }

    @Override
    public String currentAddress(CustomerEmail email) {
        return CustomerEmailService.currentAddress(email.kunde, email.recipientRole);
    }

    @Override
    public Mail render(CustomerEmail email, String to, boolean redirected) {
        return CustomerEmailContent.build(email, to, redirected, baseUrl.replaceAll("/+$", ""));
    }
}
