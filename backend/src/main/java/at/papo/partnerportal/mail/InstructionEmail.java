package at.papo.partnerportal.mail;

import at.papo.partnerportal.training.CustomerInstruction;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.Set;

// Outbox row of the instruction mails (customer-instruction spec, design D0), written in the same
// transaction as the confirmation or correction. One row per case, type and recipient.
@Entity
@Table(name = "instruction_email", uniqueConstraints = @UniqueConstraint(
        name = "uk_instruction_email", columnNames = {"instruction_id", "type", "recipientRole"}))
public class InstructionEmail extends OutboxEmail {

    public enum Type { INSTRUCTION_CONFIRMED, INSTRUCTION_CORRECTED }

    public enum RecipientRole { CUSTOMER, COMPANY }

    public record Dto(Long id, Type type, RecipientRole recipientRole, String maskedAddress, Status status,
            String skipReason, int attempts, String lastErrorCode, Instant createdAt, Instant sentAt) {
        static Dto from(InstructionEmail e) {
            return new Dto(e.id, e.type, e.recipientRole, OrderEmailDto.mask(e.recipientAddress), e.status, e.skipReason,
                    e.attempts, e.lastErrorCode, e.createdAt, e.sentAt);
        }
    }

    // Errors after which the server certainly did not take the mail.
    private static final Set<String> NOT_DELIVERED = Set.of("SMTP_UNAVAILABLE", "AUTH_FAILED", "REJECTED", "TOO_LARGE");

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "instruction_id", nullable = false, updatable = false)
    public CustomerInstruction instruction;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 32)
    public Type type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 16)
    public RecipientRole recipientRole;

    // Attempts that may have reached the recipient: raised while preparing, lowered after a certain
    // failure. A timeout or crash keeps it, so a later correction is still sent.
    @Column(nullable = false)
    public int possibleDeliveries;

    @Override
    public String typeName() {
        return type.name();
    }

    @Override
    protected void attemptFailed(String code) {
        if (NOT_DELIVERED.contains(code)) {
            possibleDeliveries--;
        }
    }
}
