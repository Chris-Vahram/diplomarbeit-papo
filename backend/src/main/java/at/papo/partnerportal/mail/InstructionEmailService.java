package at.papo.partnerportal.mail;

import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.mail.InstructionEmail.RecipientRole;
import at.papo.partnerportal.mail.InstructionEmail.Type;
import at.papo.partnerportal.mail.OutboxEmail.Status;
import at.papo.partnerportal.order.OrderItem;
import at.papo.partnerportal.training.CustomerInstruction;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.Instant;
import java.util.List;

// Queues and controls the instruction mails (design D0). The callers hold the company lock and have
// checked access to the case.
@ApplicationScoped
public class InstructionEmailService {

    static final String SUPERSEDED = "SUPERSEDED";

    @Inject
    MailConfig config;

    @Transactional(Transactional.TxType.MANDATORY)
    public void queueConfirmed(CustomerInstruction instruction) {
        queue(instruction, Type.INSTRUCTION_CONFIRMED, RecipientRole.CUSTOMER);
        queue(instruction, Type.INSTRUCTION_CONFIRMED, RecipientRole.COMPANY);
    }

    // Stops first mails that are not out yet. The customer gets a correction only if the first mail was
    // sent, is being sent or may have arrived; the sender checks that again (skipReason).
    @Transactional(Transactional.TxType.MANDATORY)
    public void correct(CustomerInstruction instruction) {
        InstructionEmail.update("status = ?1, skipReason = ?2, recipientAddress = null, claimedAt = null "
                        + "where instruction = ?3 and type = ?4 and status in ?5",
                Status.SKIPPED, SUPERSEDED, instruction, Type.INSTRUCTION_CONFIRMED,
                List.of(Status.PENDING, Status.FAILED, Status.SKIPPED));
        if (InstructionEmail.count("instruction = ?1 and type = ?2 and recipientRole = ?3 "
                        + "and (status in ?4 or possibleDeliveries > 0)", instruction, Type.INSTRUCTION_CONFIRMED,
                RecipientRole.CUSTOMER, List.of(Status.SENDING, Status.SENT)) > 0) {
            queue(instruction, Type.INSTRUCTION_CORRECTED, RecipientRole.CUSTOMER);
        }
    }

    public List<InstructionEmail.Dto> list(CustomerInstruction instruction) {
        return InstructionEmail.<InstructionEmail>list("instruction = ?1 order by id", instruction).stream()
                .map(InstructionEmail.Dto::from).toList();
    }

    @Transactional(Transactional.TxType.MANDATORY)
    public void retry(Long instructionId, Long emailId) {
        InstructionEmail email = InstructionEmail.find("id = ?1 and instruction.id = ?2", emailId, instructionId)
                .firstResult();
        if (email == null) {
            throw new ApiException(404, "E-Mail nicht gefunden.");
        }
        if (!config.enabled()) {
            throw new ApiException(409, "Der E-Mail-Versand ist nicht aktiviert.");
        }
        if (email.type == Type.INSTRUCTION_CONFIRMED && email.instruction.correctedAt != null) {
            throw new ApiException(409, "Die Einschulung wurde korrigiert. Diese E-Mail wird nicht mehr gesendet.");
        }
        if (email.status != Status.FAILED && (email.status != Status.SKIPPED || SUPERSEDED.equals(email.skipReason))) {
            throw new ApiException(409, "Nur nicht gesendete E-Mails können erneut gesendet werden.");
        }
        String address = OrderEmailService.normalize(currentAddress(email));
        if (!OrderEmailService.isValid(address)) {
            throw new ApiException(409, "Für diesen Empfänger ist keine gültige E-Mail-Adresse hinterlegt.");
        }
        // Conditional update: concurrent retries queue the mail once and a stopped mail stays stopped.
        int updated = InstructionEmail.update("status = ?1, attempts = 0, nextAttemptAt = ?2, lastErrorCode = null, "
                        + "skipReason = null, claimedAt = null, recipientAddress = ?3, deliveryMode = ?4, redirectTo = ?5 "
                        + "where id = ?6 and status = ?7 and (skipReason is null or skipReason <> ?8)",
                Status.PENDING, Instant.now(), address, config.deliveryMode(), config.redirectTarget(), emailId,
                email.status, SUPERSEDED);
        if (updated == 0) {
            throw new ApiException(409, "Die E-Mail wurde bereits erneut eingereiht oder gestoppt.");
        }
        InstructionEmail.getEntityManager().refresh(email);
    }

    static String currentAddress(InstructionEmail email) {
        if (email.recipientRole == RecipientRole.COMPANY) {
            return email.instruction.company.orderNoticeEmail;
        }
        OrderItem item = item(email.instruction);
        return item == null ? null : item.order.kunde.email;
    }

    // Order line of a local order case (positive order, negative position reference); null if missing.
    static OrderItem item(CustomerInstruction instruction) {
        return OrderItem.find("id = ?1 and order.id = ?2 and order.partner.company = ?3",
                -instruction.positionReference, instruction.orderReference, instruction.company).firstResult();
    }

    private void queue(CustomerInstruction instruction, Type type, RecipientRole role) {
        InstructionEmail email = new InstructionEmail();
        email.instruction = instruction;
        email.type = type;
        email.recipientRole = role;
        email.deliveryMode = config.deliveryMode();
        email.redirectTo = config.redirectTarget();
        String address = OrderEmailService.normalize(currentAddress(email));
        if (address == null || !config.enabled() || !OrderEmailService.isValid(address)) {
            email.status = Status.SKIPPED;
            email.skipReason = address == null ? "NO_RECIPIENT" : config.enabled() ? "INVALID_ADDRESS" : "DISABLED";
        } else {
            email.status = Status.PENDING;
            email.recipientAddress = address;
            email.nextAttemptAt = Instant.now();
        }
        email.persist();
    }
}
