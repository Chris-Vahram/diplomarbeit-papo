package at.papo.partnerportal.mail;

import at.papo.partnerportal.mail.OutboxEmail.Status;
import io.quarkus.logging.Log;
import io.quarkus.mailer.Mail;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.vertx.ext.mail.SMTPException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.UnknownHostException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeoutException;

// Send loop shared by both outboxes (send-order-emails design "Send loop", add-customer-double-
// opt-in D4): one row at a time - claim in a short transaction, send outside any transaction,
// record the outcome in its own transaction, so an error never rolls back rows already accepted
// by the mail server. At-least-once: a crash after SMTP acceptance can repeat one mail.
// ponytail: single VM, so claiming via conditional update suffices; use FOR UPDATE SKIP LOCKED
// once several backend instances run.
@ApplicationScoped
public class OutboxDelivery {

    static final int MAX_ATTEMPTS = 5;
    static final String RENDER_FAILED = "RENDER_FAILED";
    private static final Duration[] BACKOFF = {
            Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(15), Duration.ofMinutes(60)};
    private static final Duration STUCK_AFTER = Duration.ofMinutes(10);
    // Chris' decision 2026-10-15: failed mails keep the full address for 90 days (retry window),
    // then it is removed. A chosen data-minimisation value, not a statutory period.
    static final Duration ADDRESS_RETENTION = Duration.ofDays(90);

    // What differs per outbox: the entity, the log label, the current recipient and the content.
    public interface Outbox<E extends OutboxEmail> {
        Class<E> type();

        String label();

        // Current address of the row's recipient; null when it no longer exists.
        String currentAddress(E email);

        Mail render(E email, String to, boolean redirected);

        // Reason not to send this row any more, checked before every attempt; null = send.
        default String skipReason(E email) {
            return null;
        }
    }

    @Inject
    MailConfig config;

    @Inject
    MailTransport transport;

    @Inject
    EntityManager entityManager;

    public <E extends OutboxEmail> void sendDue(Outbox<E> outbox) {
        String entity = outbox.type().getSimpleName();
        Instant now = Instant.now();
        QuarkusTransaction.requiringNew().run(() -> entityManager.createQuery("update " + entity
                        + " set recipientAddress = null where status = ?1 and recipientAddress is not null and createdAt < ?2")
                .setParameter(1, Status.FAILED).setParameter(2, now.minus(ADDRESS_RETENTION)).executeUpdate());
        QuarkusTransaction.requiringNew().run(() -> entityManager.createQuery("update " + entity
                        + " set status = ?1, claimedAt = null where status = ?2 and claimedAt < ?3")
                .setParameter(1, Status.PENDING).setParameter(2, Status.SENDING).setParameter(3, now.minus(STUCK_AFTER))
                .executeUpdate());
        List<Long> due = QuarkusTransaction.requiringNew().call(() -> entityManager.createQuery("select e.id from "
                        + entity + " e where e.status = ?1 and e.nextAttemptAt <= ?2 order by e.id", Long.class)
                .setParameter(1, Status.PENDING).setParameter(2, now).setMaxResults(20).getResultList());
        due.forEach(id -> sendOne(outbox, entity, id));
    }

    private <E extends OutboxEmail> void sendOne(Outbox<E> outbox, String entity, Long id) {
        boolean claimed = QuarkusTransaction.requiringNew().call(() -> entityManager.createQuery("update " + entity
                        + " set status = ?1, claimedAt = ?2 where id = ?3 and status = ?4")
                .setParameter(1, Status.SENDING).setParameter(2, Instant.now()).setParameter(3, id)
                .setParameter(4, Status.PENDING).executeUpdate() == 1);
        if (!claimed) {
            return;
        }
        Mail mail;
        try {
            mail = QuarkusTransaction.requiringNew().call(() -> prepare(outbox, id));
        } catch (RuntimeException e) {
            // Counts as an attempt; otherwise the row would stay SENDING and stop the rest of the batch.
            // Class name only, a message could contain personal data.
            Log.warnf("%s %d: Aufbereitung fehlgeschlagen (%s)", outbox.label(), id, e.getClass().getName());
            QuarkusTransaction.requiringNew().run(() -> markFailedAttempt(outbox, id, RENDER_FAILED));
            return;
        }
        if (mail == null) {
            return;
        }
        try {
            transport.send(mail);
        } catch (RuntimeException e) {
            String code = errorCode(e);
            QuarkusTransaction.requiringNew().run(() -> markFailedAttempt(outbox, id, code));
            return;
        }
        // Accepted by the mail server. If recording SENT fails, the row stays SENDING and the
        // stuck-row recovery requeues it (at-least-once) instead of counting a failed attempt.
        try {
            QuarkusTransaction.requiringNew().run(() -> markSent(outbox, id));
        } catch (RuntimeException e) {
            Log.warnf("%s %d: Versand angenommen, Status konnte nicht gespeichert werden", outbox.label(), id);
        }
    }

    // Returns null when the row was skipped (configuration or recipient changed since queueing).
    private <E extends OutboxEmail> Mail prepare(Outbox<E> outbox, Long id) {
        E email = entityManager.find(outbox.type(), id);
        if (!config.enabled() || !Objects.equals(email.redirectTo, config.redirectTarget())) {
            skip(outbox, email, "CONFIG_CHANGED");
            return null;
        }
        String reason = outbox.skipReason(email);
        if (reason != null) {
            skip(outbox, email, reason);
            return null;
        }
        String current = normalize(outbox.currentAddress(email));
        if (current == null || !current.equals(email.recipientAddress)) {
            skip(outbox, email, "RECIPIENT_CHANGED");
            return null;
        }
        boolean redirected = email.deliveryMode == OutboxEmail.DeliveryMode.REDIRECT;
        String to = redirected ? email.redirectTo : email.recipientAddress;
        Mail mail = outbox.render(email, to, redirected);
        config.from().ifPresent(mail::setFrom);
        return mail;
    }

    private void skip(Outbox<?> outbox, OutboxEmail email, String reason) {
        email.status = Status.SKIPPED;
        email.skipReason = reason;
        email.recipientAddress = null;
        email.claimedAt = null;
        email.clearSendData();
        Log.infof("%s %d %s: SKIPPED %s", outbox.label(), email.id, email.typeName(), reason);
    }

    private <E extends OutboxEmail> void markSent(Outbox<E> outbox, Long id) {
        E email = entityManager.find(outbox.type(), id);
        email.status = Status.SENT;
        email.sentAt = Instant.now();
        email.claimedAt = null;
        email.recipientAddress = OrderEmailDto.mask(email.recipientAddress);
        email.clearSendData();
        Log.infof("%s %d %s: SENT", outbox.label(), id, email.typeName());
    }

    private <E extends OutboxEmail> void markFailedAttempt(Outbox<E> outbox, Long id, String code) {
        E email = entityManager.find(outbox.type(), id);
        email.attempts++;
        email.lastErrorCode = code;
        email.attemptFailed(code);
        email.claimedAt = null;
        if (email.attempts >= MAX_ATTEMPTS) {
            email.status = Status.FAILED;
            email.clearSendData();
        } else {
            email.status = Status.PENDING;
            email.nextAttemptAt = Instant.now().plus(BACKOFF[email.attempts - 1]);
        }
        Log.warnf("%s %d %s: %s %s (Versuch %d)", outbox.label(), id, email.typeName(), email.status, code,
                email.attempts);
    }

    static String normalize(String address) {
        return address == null || address.isBlank() ? null : address.trim();
    }

    static String errorCode(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof ConnectException || t instanceof UnknownHostException || t instanceof NoRouteToHostException) {
                return "SMTP_UNAVAILABLE";
            }
            if (t instanceof TimeoutException || t.getClass().getSimpleName().contains("Timeout")) {
                return "TIMEOUT";
            }
            String message = String.valueOf(t.getMessage()).toLowerCase();
            // "exceeds allowed size" comes from the mail client itself; 5.2.2 is a full mailbox.
            if (message.contains("exceeds allowed size") || message.contains("too large") || message.contains("size exceed")
                    || message.contains("552") && !message.contains("5.2.2")) {
                return "TOO_LARGE";
            }
            if (message.contains("auth")) {
                return "AUTH_FAILED";
            }
            if (message.contains("550") || message.contains("553") || message.contains("554") || message.contains("reject")) {
                return "REJECTED";
            }
            // Any other answer of the server: it did not take the mail.
            if (t instanceof SMTPException smtp && smtp.getReplyCode() >= 400) {
                return "REJECTED";
            }
        }
        return "OTHER";
    }
}
