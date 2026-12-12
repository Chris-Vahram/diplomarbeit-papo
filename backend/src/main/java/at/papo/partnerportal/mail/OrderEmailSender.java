package at.papo.partnerportal.mail;

import io.quarkus.mailer.Mail;
import io.quarkus.runtime.StartupEvent;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.time.Duration;

// Order mail outbox (send-order-emails); the send loop itself lives in OutboxDelivery.
@ApplicationScoped
public class OrderEmailSender implements OutboxDelivery.Outbox<OrderEmail> {

    static final int MAX_ATTEMPTS = OutboxDelivery.MAX_ATTEMPTS;
    static final Duration ADDRESS_RETENTION = OutboxDelivery.ADDRESS_RETENTION;

    @Inject
    MailConfig config;

    @Inject
    OutboxDelivery delivery;

    @Inject
    OrderEmailService orderEmailService;

    // Public address of this deployment, as for the DOI link; used for the legal text links.
    @ConfigProperty(name = "papo.public-base-url")
    String baseUrl;

    void checkConfig(@Observes StartupEvent event) {
        String problem = MailConfig.startupProblem(config.enabled(), config.from(), config.redirectTo(),
                config.allowRealRecipients());
        if (problem != null) {
            throw new IllegalStateException(problem);
        }
    }

    @Scheduled(every = "30s", delayed = "20s", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void run() {
        sendDue();
    }

    public void sendDue() {
        delivery.sendDue(this);
    }

    @Override
    public Class<OrderEmail> type() {
        return OrderEmail.class;
    }

    @Override
    public String label() {
        return "Bestell-E-Mail";
    }

    @Override
    public String currentAddress(OrderEmail email) {
        return orderEmailService.currentAddress(email.order, email.recipientRole);
    }

    @Override
    public Mail render(OrderEmail email, String to, boolean redirected) {
        return OrderEmailContent.build(email, to, redirected, baseUrl.replaceAll("/+$", ""));
    }
}
