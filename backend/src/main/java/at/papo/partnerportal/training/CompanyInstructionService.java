package at.papo.partnerportal.training;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.mail.InstructionEmail;
import at.papo.partnerportal.mail.InstructionEmailService;
import at.papo.partnerportal.order.OrderItem;
import at.papo.partnerportal.partner.PartnerTradeProofDownload;
import at.papo.partnerportal.security.CurrentActor;
import at.papo.partnerportal.security.CurrentCompany;
import io.quarkus.runtime.LaunchMode;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// Company view of the instruction cases from local test orders (customer-instruction spec, design B0).
// Development and test mode only. Write rules, locks and revision checks stay in CustomerInstructionService.
@ApplicationScoped
public class CompanyInstructionService {

    public record AssignmentRequest(Long revision, Long partnerId, String reason) {
    }

    public record ReasonRequest(Long revision, String reason) {
    }

    public record CorrectionRequest(Long revision, String reason, Boolean shareReason) {
    }

    public record Row(Long id, Long orderId, String articleName, Long areaId, String areaName, Long sellerId,
            String sellerName, Long assignedPartnerId, String assignedPartnerName, CustomerInstruction.Status status,
            boolean corrected, Instant createdAt, Instant acceptedAt, LocalDate appointmentOn) {
    }

    // assignedBy is null for automatic assignments.
    public record HistoryEntry(String partnerName, Instant assignedAt, String assignedBy, String reason,
            Instant acceptedAt, LocalDate appointmentOn) {
    }

    public record Candidate(Long id, String name, String partnerNumber, long openCases) {
    }

    // One entry for the original result and one for its correction; reason is null for a confirmation.
    public record Event(Instant at, String by, String reason) {
    }

    public record Detail(Row row, long revision, String articleNumber, String customerName, Address deliveryAddress,
            List<HistoryEntry> history, List<Candidate> candidates, Event result, Event correction,
            InstructionProof.Dto proof, List<InstructionEmail.Dto> emails) {
    }

    // Order cases carry a positive order and a negative position reference (design A).
    static final String ORDER_CASES = "company = ?1 and orderReference > 0 and positionReference < 0";

    @Inject CustomerInstructionService instructions;
    @Inject PartnerTrainingService trainingService;
    @Inject InstructionEmailService emails;
    @Inject CurrentCompany currentCompany;
    @Inject CurrentActor currentActor;

    @Transactional
    public List<Row> list() {
        CompanyProfile company = company();
        List<CustomerInstruction> cases = CustomerInstruction.list(ORDER_CASES + " order by createdAt desc, id desc", company);
        Map<Long, OrderItem> items = items(company, cases);
        Map<Long, InstructionAssignment> current = currentAssignments(cases);
        return cases.stream().map(i -> row(i, items.get(-i.positionReference), current.get(i.id))).toList();
    }

    @Transactional
    public Detail detail(Long id) {
        return detail(company(), id);
    }

    @Transactional
    public Detail assign(Long id, AssignmentRequest request) {
        CompanyProfile company = company();
        requireRevision(request == null ? null : request.revision());
        requireOrderCase(company, id);
        instructions.replace(company.id, id, request.revision(), request.partnerId(), currentActor.name(), request.reason());
        return detail(company, id);
    }

    @Transactional
    public Detail close(Long id, ReasonRequest request) {
        CompanyProfile company = company();
        requireRevision(request == null ? null : request.revision());
        requireOrderCase(company, id);
        instructions.closeWithoutEligiblePerson(company.id, id, request.revision(), request.reason(), currentActor.name());
        return detail(company, id);
    }

    @Transactional
    public Detail correct(Long id, CorrectionRequest request) {
        CompanyProfile company = company();
        requireRevision(request == null ? null : request.revision());
        requireOrderCase(company, id);
        instructions.correctPilot(company.id, id, request.revision(), request.reason(), currentActor.name());
        // The company lock is held from here on. An identical repeat finds the choice already stored.
        boolean share = Boolean.TRUE.equals(request.shareReason());
        CustomerInstruction instruction = CustomerInstruction.findById(id);
        if (instruction.correctionReasonShared == null) {
            instruction.correctionReasonShared = share;
            emails.correct(instruction);
        } else if (instruction.correctionReasonShared != share) {
            throw new ApiException(409, "Das Ergebnis wurde bereits korrigiert.");
        }
        return detail(company, id);
    }

    @Transactional
    public Detail retryEmail(Long id, Long emailId) {
        CompanyProfile company = company();
        requireOrderCase(company, id);
        emails.retry(id, emailId);
        return detail(company, id);
    }

    @Transactional
    public PartnerTradeProofDownload proof(Long id) {
        requireOrderCase(company(), id);
        return InstructionProof.download(id);
    }

    static void requireAvailable() {
        if (LaunchMode.current() == LaunchMode.NORMAL) {
            throw new ApiException(404, "Einschulungen sind hier nicht verfügbar.");
        }
    }

    private CompanyProfile company() {
        requireAvailable();
        return currentCompany.resolve();
    }

    static void requireRevision(Long revision) {
        if (revision == null) {
            throw new ApiException(400, "Bitte den Fall neu laden.");
        }
    }

    // Counts instead of loading: a case loaded before the company lock would stay cached and defeat the
    // revision check in CustomerInstructionService. The reference columns never change.
    private static void requireOrderCase(CompanyProfile company, Long id) {
        if (CustomerInstruction.count(ORDER_CASES + " and id = ?2", company, id) == 0) {
            throw new ApiException(404, "Einschulung nicht gefunden.");
        }
    }

    private Detail detail(CompanyProfile company, Long id) {
        requireOrderCase(company, id);
        CustomerInstruction instruction = CustomerInstruction.findById(id);
        OrderItem item = items(company, List.of(instruction)).get(-instruction.positionReference);
        List<HistoryEntry> history = InstructionAssignment
                .<InstructionAssignment>list("instruction = ?1 order by id", instruction).stream()
                .map(a -> new HistoryEntry(a.partner.displayName(), a.assignedAt,
                        CustomerInstructionService.AUTOMATIC.equals(a.assignedBy) ? null : a.assignedBy, a.reason,
                        a.acceptedAt, a.appointmentOn))
                .toList();
        Event result = instruction.confirmedAt != null
                ? new Event(instruction.confirmedAt, instruction.confirmedBy, null)
                : instruction.closedAt != null
                ? new Event(instruction.closedAt, instruction.closedBy, instruction.closeReason) : null;
        Event correction = instruction.correctedAt == null ? null
                : new Event(instruction.correctedAt, instruction.correctedBy, instruction.correctionReason);
        return new Detail(row(instruction, item, InstructionAssignment.current(instruction)), instruction.revision,
                item == null ? null : item.product.articleNumber,
                item == null ? null : item.order.customerDisplayName(),
                item == null ? null : item.order.shippingAddress,
                history, result == null ? candidates(instruction) : List.of(), result, correction,
                InstructionProof.dto(instruction), emails.list(instruction));
    }

    // Suggestions read without a lock, in the order of the automatic choice; saving checks again.
    private List<Candidate> candidates(CustomerInstruction instruction) {
        Map<Long, Long> workload = instructions.openOrderCases(instruction.company);
        return instructions.ownersInArea(instruction.company, instruction.specialistArea, LockModeType.NONE).stream()
                .filter(p -> trainingService.eligibleForInstruction(p, instruction.specialistArea))
                .map(p -> new Candidate(p.id, p.displayName(), p.partnerNumber, workload.getOrDefault(p.id, 0L)))
                .sorted(Comparator.comparingLong(Candidate::openCases).thenComparing(Candidate::id))
                .toList();
    }

    // Order lines of the cases by position id; position, order and company must match together.
    static Map<Long, OrderItem> items(CompanyProfile company, List<CustomerInstruction> cases) {
        if (cases.isEmpty()) {
            return Map.of();
        }
        Map<Long, Long> orderByPosition = cases.stream()
                .collect(Collectors.toMap(i -> -i.positionReference, i -> i.orderReference));
        return OrderItem.<OrderItem>list("""
                from OrderItem i join fetch i.order o join fetch i.product
                where i.id in ?1 and o.partner.company = ?2
                """, orderByPosition.keySet(), company).stream()
                .filter(i -> i.order.id.equals(orderByPosition.get(i.id)))
                .collect(Collectors.toMap(i -> i.id, Function.identity()));
    }

    // Latest assignment entry per case.
    static Map<Long, InstructionAssignment> currentAssignments(List<CustomerInstruction> cases) {
        return cases.isEmpty() ? Map.of() : InstructionAssignment.<InstructionAssignment>list("""
                id in (select max(a.id) from InstructionAssignment a where a.instruction in ?1 group by a.instruction)
                """, cases).stream().collect(Collectors.toMap(a -> a.instruction.id, Function.identity()));
    }

    private static Row row(CustomerInstruction i, OrderItem item, InstructionAssignment current) {
        return new Row(i.id, i.orderReference, item == null ? null : item.product.name,
                i.specialistArea.id, i.specialistArea.name, i.seller.id, i.seller.displayName(),
                i.assignedPartner == null ? null : i.assignedPartner.id,
                i.assignedPartner == null ? null : i.assignedPartner.displayName(),
                i.status, i.correctedAt != null, i.createdAt,
                current == null ? null : current.acceptedAt, current == null ? null : current.appointmentOn);
    }
}
