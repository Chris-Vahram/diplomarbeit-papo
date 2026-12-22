package at.papo.partnerportal.mail;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.mail.InstructionEmail.RecipientRole;
import at.papo.partnerportal.mail.InstructionEmail.Type;
import at.papo.partnerportal.order.OrderItem;
import at.papo.partnerportal.training.CustomerInstruction;
import at.papo.partnerportal.training.InstructionProof;
import io.quarkus.mailer.Mail;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

// German instruction mails (design D0); texts approved by Chris on 22.12.2026.
final class InstructionEmailContent {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private InstructionEmailContent() {
    }

    static Mail build(InstructionEmail email, String to, boolean redirected) {
        CustomerInstruction instruction = email.instruction;
        CompanyProfile company = instruction.company;
        OrderItem item = InstructionEmailService.item(instruction);
        InstructionProof proof = InstructionProof.of(instruction);
        if (item == null || proof == null) {
            throw new IllegalStateException("Bestellposition oder Nachweis fehlt");
        }
        boolean customer = email.recipientRole == RecipientRole.CUSTOMER;
        String partner = instruction.assignedPartner.displayName();
        String order = "Bestellung Nr. " + instruction.orderReference;
        MailLayout mail = new MailLayout();
        if (redirected) {
            mail.banner("Testumleitung – ursprünglich an: " + (customer ? "Endkunde" : "Firma"));
        }
        if (email.type == Type.INSTRUCTION_CORRECTED) {
            mail.title("Korrektur zu Ihrer Einschulung", order)
                    .paragraph("Guten Tag " + item.order.customerPersonName() + ",")
                    .paragraph("wir haben Ihnen gemeldet, dass Ihre Einschulung für " + item.product.name + " am "
                            + proof.performedOn.format(DATE)
                            + " durchgeführt wurde. Diese Meldung wurde korrigiert und gilt nicht mehr.");
            if (Boolean.TRUE.equals(instruction.correctionReasonShared)) {
                mail.section("Grund").lines(instruction.correctionReason.lines().toList());
            }
            contact(mail, company, "Bei Fragen wenden Sie sich bitte an:");
            return mail.build(to, "Korrektur zu Ihrer Einschulung, " + order, company.businessName);
        }
        boolean paper = proof.type == InstructionProof.Type.PAPER;
        if (customer) {
            mail.title("Ihre Einschulung wurde durchgeführt", order)
                    .paragraph("Guten Tag " + item.order.customerPersonName() + ",")
                    .paragraph(partner + " hat uns gemeldet, dass Ihre Einschulung durchgeführt wurde.");
        } else {
            mail.title("Einschulung durchgeführt", order)
                    .paragraph("Guten Tag,")
                    .paragraph(partner + " hat die Durchführung einer Einschulung bestätigt.");
        }
        List<String[]> facts = new ArrayList<>();
        if (!customer) {
            facts.add(new String[] {"Endkunde", item.order.customerDisplayName()});
        }
        facts.add(new String[] {"Artikel", item.product.name});
        facts.add(new String[] {"Bestellung", "Nr. " + instruction.orderReference});
        facts.add(new String[] {"Durchgeführt am", proof.performedOn.format(DATE)});
        facts.add(new String[] {"Durchgeführt von", proof.performedBy});
        if (!customer) {
            facts.add(new String[] {"Bestätigung", Boolean.TRUE.equals(proof.personalLogin)
                    ? "Mit persönlichem Login bestätigt" : "Person nicht nachgewiesen"});
        }
        facts.add(new String[] {"Partner", partner});
        mail.section("Übersicht").facts(facts);
        if (proof.note != null) {
            mail.section("Bemerkung").lines(proof.note.lines().toList());
        }
        if (!customer) {
            if (paper) {
                mail.paragraph("Das Papierformular finden Sie im Portal im Fall unter „Einschulungen“.");
            }
            return mail.build(to, "Einschulung zu " + order + " durchgeführt", company.businessName);
        }
        if (paper) {
            mail.paragraph("Das ausgefüllte Formular finden Sie im Anhang.");
        }
        contact(mail, company, "Stimmt etwas nicht? Dann wenden Sie sich bitte an:");
        Mail result = mail.build(to, "Ihre Einschulung zu " + order, company.businessName);
        return paper ? result.addAttachment(proof.filename, proof.data, proof.contentType) : result;
    }

    // Company name plus the optional contact fields of the company profile.
    private static void contact(MailLayout mail, CompanyProfile company, String intro) {
        List<String> lines = new ArrayList<>(List.of(company.businessName));
        if (company.contactEmail != null && !company.contactEmail.isBlank()) {
            lines.add("E-Mail: " + company.contactEmail);
        }
        if (company.contactPhone != null && !company.contactPhone.isBlank()) {
            lines.add("Telefon: " + company.contactPhone);
        }
        mail.section("Kontakt").paragraph(intro).lines(lines);
    }
}
