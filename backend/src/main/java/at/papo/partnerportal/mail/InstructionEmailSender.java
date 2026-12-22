package at.papo.partnerportal.mail;

import at.papo.partnerportal.mail.InstructionEmail.RecipientRole;
import at.papo.partnerportal.mail.InstructionEmail.Type;
import at.papo.partnerportal.training.CustomerInstructionService;
import io.quarkus.mailer.Mail;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

// Instruction mail outbox (design D0); same send loop as the order mails.
@ApplicationScoped
public class InstructionEmailSender implements OutboxDelivery.Outbox<InstructionEmail> {

    @Inject
    OutboxDelivery delivery;

    @Scheduled(every = "30s", delayed = "40s", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void run() {
        sendDue();
    }

    // Rows of a pilot database stay untouched if it is later used in normal mode.
    public void sendDue() {
        if (!CustomerInstructionService.pilotMode()) {
            return;
        }
        delivery.sendDue(this);
    }

    @Override
    public Class<InstructionEmail> type() {
        return InstructionEmail.class;
    }

    @Override
    public String label() {
        return "Einschulungs-E-Mail";
    }

    @Override
    public String currentAddress(InstructionEmail email) {
        return InstructionEmailService.currentAddress(email);
    }

    // A corrected case sends no first mail any more. A correction needs a first mail that may have
    // arrived; it is never in flight here because one loop sends all rows in order.
    @Override
    public String skipReason(InstructionEmail email) {
        boolean stopped = email.type == Type.INSTRUCTION_CONFIRMED ? email.instruction.correctedAt != null
                : InstructionEmail.count("instruction = ?1 and type = ?2 and recipientRole = ?3 and possibleDeliveries > 0",
                        email.instruction, Type.INSTRUCTION_CONFIRMED, RecipientRole.CUSTOMER) == 0;
        return stopped ? InstructionEmailService.SUPERSEDED : null;
    }

    @Override
    public Mail render(InstructionEmail email, String to, boolean redirected) {
        Mail mail = InstructionEmailContent.build(email, to, redirected);
        email.possibleDeliveries++;
        return mail;
    }
}
