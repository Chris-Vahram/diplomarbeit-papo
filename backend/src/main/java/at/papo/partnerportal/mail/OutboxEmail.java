package at.papo.partnerportal.mail;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;

import java.time.Instant;

// Delivery state shared by the order and customer mail outboxes (add-customer-double-opt-in D4);
// the columns are the former OrderEmail columns, so order_email keeps its schema.
@MappedSuperclass
public abstract class OutboxEmail extends PanacheEntity {

    public enum Status { PENDING, SENDING, SENT, FAILED, SKIPPED }

    public enum DeliveryMode { LIVE, REDIRECT }

    // Full address only while it may still be needed (pending/failed); masked once sent,
    // null for rows skipped at creation (data minimisation, send-order-emails design "Privacy").
    public String recipientAddress;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public DeliveryMode deliveryMode;

    // Test inbox snapshot for REDIRECT rows; a changed inbox counts as a changed configuration.
    public String redirectTo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public Status status;

    // DISABLED, INVALID_ADDRESS, NO_RECIPIENT, CONFIG_CHANGED, RECIPIENT_CHANGED, SUPERSEDED
    public String skipReason;

    @Column(nullable = false)
    public int attempts;

    public Instant nextAttemptAt;

    public Instant claimedAt;

    // Allowlisted codes only, never raw exception text (no addresses in the database log trail).
    public String lastErrorCode;

    @Column(nullable = false)
    public Instant createdAt = Instant.now();

    public Instant sentAt;

    // Name of the mail type for logs (never addresses or contents).
    public abstract String typeName();

    // Called once the row is finished (sent, skipped, failed for good): drop data that was only
    // needed for sending.
    protected void clearSendData() {
    }

    // Called after each failed attempt with its error code.
    protected void attemptFailed(String code) {
    }
}
