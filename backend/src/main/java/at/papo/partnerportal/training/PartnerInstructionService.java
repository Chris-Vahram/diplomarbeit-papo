package at.papo.partnerportal.training;

import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.mail.InstructionEmailService;
import at.papo.partnerportal.order.OrderItem;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.partner.PartnerLogin;
import at.papo.partnerportal.partner.PartnerTradeProofDownload;
import at.papo.partnerportal.partner.PartnerTradeProofService;
import at.papo.partnerportal.partner.PartnerTradeProofValidator;
import at.papo.partnerportal.security.CurrentActor;
import at.papo.partnerportal.security.CurrentPartner;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

// Assigned partner's view of the local order cases (customer-instruction spec, design C0). Development
// and test mode only. A case is visible only while it is assigned to the calling partner.
@ApplicationScoped
public class PartnerInstructionService {

    public record AcceptanceRequest(Long revision, LocalDate appointmentOn) {
    }

    public record Row(Long id, Long orderId, String articleName, String areaName, CustomerInstruction.Status status,
            boolean corrected, Instant acceptedAt, LocalDate appointmentOn, Instant createdAt) {
    }

    // customerPhone only after the acceptance; loginPersonName is the person of the calling login, null if shared.
    public record Detail(Row row, long revision, String articleNumber, String customerName, Address deliveryAddress,
            String customerPhone, Instant confirmedAt, InstructionProof.Dto proof, String loginPersonName) {
    }

    // Checked confirmation input. The reference covers all fields and the file, so an identical retry is
    // recognised by CustomerInstructionService.confirmPilot. personal and performedBy say what the form
    // showed; for a personal login the name is left out of the reference (contentReference).
    public record Confirmation(long revision, InstructionProof.Type type, String performedBy, LocalDate performedOn,
            String note, byte[] data, String contentType, String filename, String reference, boolean personal,
            String contentReference) {

        static Confirmation of(String revision, String type, String performedBy, String performedOn, String note,
                String confirmed, String personal, byte[] data, String filename, String declaredType) {
            long expected;
            try {
                expected = Long.parseLong(revision == null ? "" : revision.strip());
            } catch (NumberFormatException exception) {
                throw new ApiException(400, "Bitte den Fall neu laden.");
            }
            if (!"true".equals(confirmed)) {
                throw new ApiException(400, "Bitte die Durchführung bestätigen.");
            }
            String person = performedBy == null ? "" : performedBy.strip();
            if (person.isEmpty() || person.length() > 120 || person.chars().anyMatch(Character::isISOControl)) {
                throw new ApiException(400, "Bitte den Namen der ausführenden Person angeben (höchstens 120 Zeichen).");
            }
            LocalDate date;
            try {
                date = LocalDate.parse(performedOn == null ? "" : performedOn.strip());
            } catch (DateTimeParseException exception) {
                throw new ApiException(400, "Bitte das Datum der Durchführung angeben.");
            }
            // Browsers send line breaks in form fields as CRLF but count one character.
            String text = note == null || note.isBlank() ? null : note.replace("\r\n", "\n").strip();
            if (text != null && (text.length() > 1000 || text.indexOf(0) >= 0)) {
                throw new ApiException(400, "Die Bemerkung darf höchstens 1.000 Zeichen lang sein.");
            }
            InstructionProof.Type proofType;
            if ("ONLINE".equals(type)) {
                proofType = InstructionProof.Type.ONLINE;
            } else if ("PAPER".equals(type)) {
                proofType = InstructionProof.Type.PAPER;
            } else {
                throw new ApiException(400, "Bitte Onlineformular oder Papierformular wählen.");
            }
            if (proofType == InstructionProof.Type.ONLINE && data != null) {
                throw new ApiException(400, "Zum Onlineformular kann keine Datei hochgeladen werden.");
            }
            String contentType = proofType == InstructionProof.Type.PAPER
                    ? PartnerTradeProofValidator.validate(data, filename, declaredType) : null;
            return new Confirmation(expected, proofType, person, date, text, data, contentType,
                    data == null ? null : PartnerTradeProofService.safeFilename(filename),
                    proofType + ":" + hash(person, date.toString(), text, data), "true".equals(personal),
                    proofType + ":" + hash(null, date.toString(), text, data));
        }

        String personalReference(String subject) {
            return contentReference + ":" + hash(subject, "", null, null);
        }

        // Length before each field keeps different inputs apart ("A" + "BC" versus "AB" + "C").
        private static String hash(String person, String date, String note, byte[] data) {
            try {
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                for (byte[] field : new byte[][] {person == null ? null : person.getBytes(StandardCharsets.UTF_8),
                        date.getBytes(StandardCharsets.UTF_8),
                        note == null ? null : note.getBytes(StandardCharsets.UTF_8), data}) {
                    digest.update(ByteBuffer.allocate(4).putInt(field == null ? -1 : field.length).array());
                    if (field != null) {
                        digest.update(field);
                    }
                }
                return HexFormat.of().formatHex(digest.digest());
            } catch (NoSuchAlgorithmException exception) {
                throw new IllegalStateException(exception);
            }
        }
    }

    private static final String OWN_CASES = CompanyInstructionService.ORDER_CASES
            + " and assignedPartner = ?2 and status <> ?3";

    @Inject CustomerInstructionService instructions;
    @Inject InstructionEmailService emails;
    @Inject CurrentPartner currentPartner;
    @Inject CurrentActor currentActor;

    @Transactional
    public List<Row> list() {
        Partner partner = partner();
        List<CustomerInstruction> cases = CustomerInstruction.list(OWN_CASES + " order by createdAt desc, id desc",
                partner.company, partner, CustomerInstruction.Status.KEINE_BERECHTIGTE_PERSON);
        Map<Long, OrderItem> items = CompanyInstructionService.items(partner.company, cases);
        Map<Long, InstructionAssignment> current = CompanyInstructionService.currentAssignments(cases);
        return cases.stream().map(i -> row(i, items.get(-i.positionReference), current.get(i.id))).toList();
    }

    @Transactional
    public Detail detail(Long id) {
        return detail(partner(), id);
    }

    @Transactional
    public Detail accept(Long id, AcceptanceRequest request) {
        Partner partner = partner();
        CompanyInstructionService.requireRevision(request == null ? null : request.revision());
        LocalDate today = LocalDate.now(PartnerTrainingService.ZONE);
        if (request.appointmentOn() != null && (request.appointmentOn().isBefore(today)
                || request.appointmentOn().isAfter(today.plusYears(5)))) {
            throw new ApiException(400, "Der Termin muss zwischen heute und in fünf Jahren liegen.");
        }
        currentPartner.lockLogin();
        requireOwnCase(partner, id);
        instructions.accept(partner.company.id, id, request.revision(), partner.id, currentActor.name(),
                request.appointmentOn());
        return detail(partner, id);
    }

    @Transactional
    public Detail confirm(Long id, Confirmation input) {
        Partner partner = partner();
        PartnerLogin login = currentPartner.lockLogin();
        requireOwnCase(partner, id);
        // A repeated request is compared the way the stored confirmation was made.
        InstructionProof.Confirmer stored = InstructionProof.confirmer(id);
        boolean personal = stored == null ? login.personName != null : stored.personalLogin();
        String person = input.performedBy();
        if (stored == null) {
            if (input.personal() != personal || personal && !login.personName.equals(person)) {
                throw new ApiException(409, "Die Angaben zu Ihrem Login haben sich geändert. Bitte erneut prüfen und bestätigen.");
            }
        } else if (input.personal() && !personal) {
            // A colleague confirmed with a typed name meanwhile; that is not this person's confirmation.
            throw new ApiException(409, "Die Einschulung wurde bereits bestätigt.");
        } else if (personal && login.oidcSubject.equals(stored.subject())) {
            person = stored.name(); // the company may have corrected the name since
        }
        instructions.confirmPilot(partner.company.id, id, input.revision(), partner.id, person,
                personal ? input.personalReference(login.oidcSubject) : input.reference());
        // The company lock is held from here on; a rejected check rolls the confirmation back.
        CustomerInstruction instruction = CustomerInstruction.findById(id);
        if (InstructionProof.count("instruction", instruction) == 0) {
            if (InstructionAssignment.current(instruction).acceptedAt == null) {
                throw new ApiException(409, "Bitte die Einschulung zuerst annehmen.");
            }
            LocalDate today = LocalDate.now(PartnerTrainingService.ZONE);
            LocalDate created = LocalDate.ofInstant(instruction.createdAt, PartnerTrainingService.ZONE);
            if (input.performedOn().isAfter(today) || input.performedOn().isBefore(created)) {
                throw new ApiException(400, "Das Datum muss zwischen der Bestellung und heute liegen.");
            }
            InstructionProof proof = new InstructionProof();
            proof.instruction = instruction;
            proof.type = input.type();
            proof.performedBy = person;
            proof.personalLogin = personal;
            proof.confirmedBySubject = login.oidcSubject;
            proof.performedOn = input.performedOn();
            proof.note = input.note();
            proof.confirmedByLogin = currentActor.name();
            proof.data = input.data();
            proof.contentType = input.contentType();
            proof.filename = input.filename();
            proof.persistAndFlush();
            emails.queueConfirmed(instruction);
        }
        return detail(partner, id);
    }

    @Transactional
    public PartnerTradeProofDownload proof(Long id) {
        lockOwnCase(partner(), id);
        return InstructionProof.download(id);
    }

    private Partner partner() {
        CompanyInstructionService.requireAvailable();
        return currentPartner.resolve();
    }

    // For writes: counts instead of loading, see CompanyInstructionService.requireOrderCase.
    private static void requireOwnCase(Partner partner, Long id) {
        if (CustomerInstruction.count(OWN_CASES + " and id = ?4", partner.company, partner,
                CustomerInstruction.Status.KEINE_BERECHTIGTE_PERSON, id) == 0) {
            throw new ApiException(404, "Einschulung nicht gefunden.");
        }
    }

    // For reads: the shared row lock holds the assignment until all data is collected, so a parallel
    // reassignment comes either completely before (404) or after this answer.
    private static CustomerInstruction lockOwnCase(Partner partner, Long id) {
        CustomerInstruction instruction = CustomerInstruction.<CustomerInstruction>find(OWN_CASES + " and id = ?4",
                partner.company, partner, CustomerInstruction.Status.KEINE_BERECHTIGTE_PERSON, id)
                .withLock(LockModeType.PESSIMISTIC_READ).firstResult();
        if (instruction == null) {
            throw new ApiException(404, "Einschulung nicht gefunden.");
        }
        return instruction;
    }

    private Detail detail(Partner partner, Long id) {
        CustomerInstruction instruction = lockOwnCase(partner, id);
        OrderItem item = CompanyInstructionService.items(partner.company, List.of(instruction))
                .get(-instruction.positionReference);
        InstructionAssignment current = InstructionAssignment.current(instruction);
        boolean contact = item != null && current.acceptedAt != null;
        return new Detail(row(instruction, item, current), instruction.revision,
                item == null ? null : item.product.articleNumber,
                item == null ? null : item.order.customerDisplayName(),
                item == null ? null : item.order.shippingAddress,
                // Orders store no phone number; this is the customer's current one.
                contact ? item.order.kunde.phone : null,
                instruction.confirmedAt, InstructionProof.dto(instruction), currentPartner.login().personName);
    }

    private static Row row(CustomerInstruction i, OrderItem item, InstructionAssignment current) {
        return new Row(i.id, i.orderReference, item == null ? null : item.product.name, i.specialistArea.name, i.status,
                i.correctedAt != null, current.acceptedAt, current.appointmentOn, i.createdAt);
    }
}
