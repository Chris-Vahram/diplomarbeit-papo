package at.papo.partnerportal.training;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.category.SpecialistArea;
import at.papo.partnerportal.category.SpecialistAreaService;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.order.OrderItem;
import at.papo.partnerportal.order.OrderPurpose;
import at.papo.partnerportal.partner.Partner;
import io.quarkus.runtime.LaunchMode;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.ConfigProvider;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// Internal pilot service; order integration is restricted to local opt-in test articles.
@ApplicationScoped
public class CustomerInstructionService {

    public record PilotOrder(Long orderReference, Long positionReference, Long sellerId, Long areaId,
            int quantity, boolean set, Boolean requiresInstruction, Boolean discountedOwnPurchase) {
    }

    public record Assignment(Long caseId, String serviceKey, Long sellerId, Long assignedPartnerId,
            CustomerInstruction.Status status, long revision) {
    }

    public enum Outcome { DURCHGEFUEHRT, KEINE_BERECHTIGTE_PERSON }

    static final String AUTOMATIC = "pilot-automatic";

    enum Relevance { RELEVANT, EXCLUDED, UNRESOLVED }

    // One consumer handles both outcomes (D13): performingPartnerId and reason are null/set by outcome;
    // completedAt is the confirmation or closing time.
    public record PilotHandoff(Long companyId, String serviceKey, Long orderReference, Long positionReference,
            Long performingPartnerId, Instant completedAt, CustomerInstruction.Status proofStatus, Outcome outcome,
            String reason) {
    }

    @Inject EntityManager entityManager;
    @Inject SpecialistAreaService specialistAreaService;
    @Inject PartnerTrainingService trainingService;

    @Transactional
    public Optional<Assignment> startPilot(Long companyId, PilotOrder order) {
        if (order == null || !positive(order.orderReference()) || !positive(order.positionReference())
                || !positive(order.sellerId()) || !positive(order.areaId()) || order.quantity() != 1
                || order.set() || order.requiresInstruction() == null || order.discountedOwnPurchase() == null) {
            throw new ApiException(400, "Für den Pilot ist ein eindeutiger Einzelartikel mit Menge eins erforderlich.");
        }
        CompanyProfile company = lockCompany(companyId);
        return start(company, order, false);
    }

    @Transactional
    Relevance previewStored(Long companyId, Long orderId, Long positionId, boolean standaloneConfirmed) {
        return relevance(storedItem(companyId, orderId, positionId), standaloneConfirmed, companyId);
    }

    @Transactional
    Optional<Assignment> startStored(Long companyId, Long orderId, Long positionId, boolean standaloneConfirmed) {
        CompanyProfile company = lockCompany(companyId);
        OrderItem item = storedItem(companyId, orderId, positionId);
        if (relevance(item, standaloneConfirmed, companyId) != Relevance.RELEVANT) {
            return Optional.empty();
        }
        // Synthetic pilot IDs are positive. Reserve negative order references for stored test cases only.
        return start(company, new PilotOrder(-orderId, positionId, item.order.partner.id,
                item.specialistArea.id, 1, false, true, false), false);
    }

    private OrderItem storedItem(Long companyId, Long orderId, Long positionId) {
        if (!positive(companyId) || !positive(orderId) || !positive(positionId)) {
            throw new ApiException(404, "Bestellposition nicht gefunden.");
        }
        OrderItem item = OrderItem.find("from OrderItem i where i.id = ?1 and i.order.id = ?2 and i.order.partner.company.id = ?3",
                positionId, orderId, companyId).firstResult();
        if (item == null) {
            throw new ApiException(404, "Bestellposition nicht gefunden.");
        }
        return item;
    }

    private Relevance relevance(OrderItem item, boolean standaloneConfirmed, Long companyId) {
        if (Boolean.FALSE.equals(item.requiresInstructionSnapshot)
                || (item.order.purpose == OrderPurpose.OWN && item.ownDiscountPercent != null
                && item.ownDiscountPercent.signum() > 0)) {
            return Relevance.EXCLUDED;
        }
        if (!standaloneConfirmed || item.quantity != 1 || item.order.purpose != OrderPurpose.CUSTOMER
                || item.ownDiscountPercent != null || !Boolean.TRUE.equals(item.requiresInstructionSnapshot) || item.specialistArea == null
                || !companyId.equals(item.specialistArea.company.id)) {
            return Relevance.UNRESOLVED;
        }
        return Relevance.RELEVANT;
    }

    // The whole pilot (order trigger, REST, mails) runs in development and test mode only.
    public static boolean pilotMode() {
        LaunchMode mode = LaunchMode.current();
        return mode == LaunchMode.DEVELOPMENT || mode == LaunchMode.TEST;
    }

    private Set<String> pilotArticles(Long companyId) {
        if (!pilotMode()) {
            return Set.of();
        }
        String configured = ConfigProvider.getConfig()
                .getOptionalValue("papo.instruction.pilot.articles", String.class).orElse("");
        String prefix = companyId + ":";
        return Arrays.stream(configured.split(",")).map(String::strip)
                .filter(entry -> entry.startsWith(prefix)).collect(Collectors.toUnmodifiableSet());
    }

    @Transactional(Transactional.TxType.MANDATORY)
    public boolean lockForOrderPilot(Partner partner) {
        if (pilotArticles(partner.company.id).isEmpty()) {
            return true;
        }
        CompanyProfile company = lockCompany(partner.company.id);
        Partner seller = lockPartner(company, partner.id);
        entityManager.refresh(seller);
        return seller.active;
    }

    @Transactional(Transactional.TxType.MANDATORY)
    public void startOrderPilot(Order order) {
        if (!pilotMode()) return;
        if (order == null || order.partner == null || order.partner.company == null) {
            throw new IllegalArgumentException("Order and seller required");
        }
        Set<String> configured = pilotArticles(order.partner.company.id);
        if (configured.isEmpty()) {
            return;
        }
        if (!entityManager.contains(order) || !positive(order.id) || !positive(order.partner.id)) {
            throw new IllegalArgumentException("Managed order required");
        }
        CompanyProfile company = lockCompany(order.partner.company.id);
        Partner seller = lockPartner(company, order.partner.id);
        entityManager.refresh(seller);
        for (OrderItem item : order.items) {
            if (!entityManager.contains(item) || item.order == null || !order.id.equals(item.order.id)
                    || !positive(item.id) || item.product == null || !positive(item.product.id)
                    || item.product.company == null || !company.id.equals(item.product.company.id)) {
                throw new IllegalArgumentException("Managed order item required");
            }
            if (configured.contains(company.id + ":" + item.product.id)
                    && relevance(item, true, company.id) == Relevance.RELEVANT) {
                start(company, new PilotOrder(order.id, -item.id, order.partner.id,
                        item.specialistArea.id, 1, false, true, false), true);
            }
        }
    }

    private Optional<Assignment> start(CompanyProfile company, PilotOrder order, boolean orderPilot) {
        CustomerInstruction existing = CustomerInstruction.find(
                "company = ?1 and orderReference = ?2 and positionReference = ?3",
                company, order.orderReference(), order.positionReference()).firstResult();
        boolean required = order.requiresInstruction() && !order.discountedOwnPurchase();
        if (existing != null) {
            if (!required || !existing.seller.id.equals(order.sellerId())
                    || !existing.specialistArea.id.equals(order.areaId())) {
                throw new ApiException(409, "Die Bestellinformationen stimmen nicht mit der gespeicherten Leistung überein.");
            }
            return Optional.of(dto(existing));
        }
        if (!required) {
            return Optional.empty();
        }
        Partner seller = lockPartner(company, order.sellerId());
        // Loading the order may have cached the seller before the lock was acquired.
        entityManager.refresh(seller);
        SpecialistArea area = SpecialistArea.find("id = ?1 and company = ?2", order.areaId(), company).firstResult();
        if (area == null) {
            throw new ApiException(404, "Fachbereich nicht gefunden.");
        }
        if (orderPilot) {
            entityManager.refresh(area);
        }
        CustomerInstruction instruction = new CustomerInstruction();
        instruction.company = company;
        instruction.orderReference = order.orderReference();
        instruction.positionReference = order.positionReference();
        instruction.seller = seller;
        instruction.specialistArea = area;
        instruction.status = CustomerInstruction.Status.ZUTEILUNG_ERFORDERLICH;
        instruction.persist();
        if (trainingService.eligibleForInstruction(seller, area)) {
            assign(instruction, seller, AUTOMATIC, null);
        } else if (orderPilot) {
            var candidates = ownersInArea(company, area, LockModeType.PESSIMISTIC_WRITE);
            candidates.forEach(entityManager::refresh);
            Map<Long, Long> workload = openOrderCases(company);
            candidates.stream().filter(p -> trainingService.eligibleForInstruction(p, area))
                    .min(Comparator.comparingLong((Partner p) -> workload.getOrDefault(p.id, 0L))
                            .thenComparing(p -> p.id))
                    .ifPresent(p -> assign(instruction, p, AUTOMATIC, null));
        }
        entityManager.flush();
        return Optional.of(dto(instruction));
    }

    // Partners of the company with running ownership in the area. Eligibility is checked separately.
    List<Partner> ownersInArea(CompanyProfile company, SpecialistArea area, LockModeType lock) {
        return Partner.<Partner>find("""
                company = ?1 and id in (select o.partner.id from PartnerOwnership o
                    where o.company = ?1 and o.specialistArea = ?2 and o.endedOn is null)
                order by id
                """, company, area).withLock(lock).list();
    }

    // Open assigned cases of the local order source per partner.
    Map<Long, Long> openOrderCases(CompanyProfile company) {
        Map<Long, Long> workload = new HashMap<>();
        entityManager.createQuery("""
                select i.assignedPartner.id, count(i) from CustomerInstruction i
                where i.company = :company and i.orderReference > 0 and i.positionReference < 0
                    and i.status = :status group by i.assignedPartner.id
                """, Object[].class).setParameter("company", company)
                .setParameter("status", CustomerInstruction.Status.ZUGETEILT).getResultList()
                .forEach(row -> workload.put((Long) row[0], (Long) row[1]));
        return workload;
    }

    @Transactional
    public Assignment replace(Long companyId, Long caseId, long expectedRevision, Long partnerId, String actor) {
        return replace(companyId, caseId, expectedRevision, partnerId, actor, null);
    }

    @Transactional
    public Assignment replace(Long companyId, Long caseId, long expectedRevision, Long partnerId, String actor,
            String reason) {
        String text = reason == null || reason.isBlank() ? null : reason.strip();
        if (text != null && !validReason(text)) {
            throw new ApiException(400, "Der Grund muss 3 bis 500 Zeichen lang sein.");
        }
        if (!positive(partnerId) || !validReference(actor)) {
            throw new ApiException(400, "Partner und Bearbeiter angeben.");
        }
        CustomerInstruction instruction = find(lockCompany(companyId), caseId);
        checkRevision(instruction, expectedRevision);
        if (instruction.confirmedAt != null) {
            throw new ApiException(409, "Die bestätigte Einschulung kann nicht neu zugeteilt werden.");
        }
        rejectClosed(instruction);
        Partner partner = lockPartner(instruction.company, partnerId);
        entityManager.refresh(partner);
        entityManager.refresh(instruction.specialistArea);
        if (!trainingService.eligibleForInstruction(partner, instruction.specialistArea)) {
            throw new ApiException(400, "Der Partner ist für diesen Fachbereich nicht einschulungsberechtigt.");
        }
        if (instruction.assignedPartner == null || !instruction.assignedPartner.id.equals(partnerId)) {
            assign(instruction, partner, actor, text);
            entityManager.flush();
        }
        return dto(instruction);
    }

    @Transactional
    public Assignment checkCurrentAssignment(Long companyId, Long caseId, long expectedRevision, Long partnerId) {
        CustomerInstruction instruction = find(lockCompany(companyId), caseId);
        requireAssignee(instruction, partnerId);
        checkConfirmationAllowed(instruction, expectedRevision, partnerId);
        return dto(instruction);
    }

    // Acceptance by the assigned partner; a repeated call only changes the appointment. The case itself
    // does not change, so its revision is raised explicitly and at once (the response carries it).
    @Transactional
    public void accept(Long companyId, Long caseId, long expectedRevision, Long partnerId, String actor,
            LocalDate appointmentOn) {
        CustomerInstruction instruction = find(lockCompany(companyId), caseId);
        requireAssignee(instruction, partnerId);
        checkConfirmationAllowed(instruction, expectedRevision, partnerId);
        InstructionAssignment assignment = InstructionAssignment.current(instruction);
        if (assignment.acceptedAt == null) {
            assignment.acceptedAt = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
            assignment.acceptedBy = actor;
        }
        assignment.appointmentOn = appointmentOn;
        entityManager.lock(instruction, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
        entityManager.flush();
    }

    // Identity and proof are references of the caller (PartnerInstructionService or synthetic tests).
    // No mail or financial consumer is connected.
    @Transactional
    public PilotHandoff confirmPilot(Long companyId, Long caseId, long expectedRevision, Long partnerId,
            String syntheticActor, String syntheticProof) {
        if (!validReference(syntheticActor) || !validReference(syntheticProof)) {
            throw new ApiException(400, "Für den Pilot sind eine Person und eine Belegreferenz erforderlich.");
        }
        CustomerInstruction instruction = find(lockCompany(companyId), caseId);
        requireAssignee(instruction, partnerId);
        rejectCorrected(instruction);
        if (instruction.confirmedAt != null) {
            if (Objects.equals(instruction.confirmedFromRevision, expectedRevision)
                    && instruction.confirmedBy.equals(syntheticActor)
                    && instruction.proofReference.equals(syntheticProof)) {
                return handoff(instruction);
            }
            throw new ApiException(409, "Die Einschulung wurde bereits bestätigt.");
        }
        checkConfirmationAllowed(instruction, expectedRevision, partnerId);
        instruction.confirmedFromRevision = expectedRevision;
        instruction.confirmedBy = syntheticActor;
        instruction.proofReference = syntheticProof;
        instruction.confirmedAt = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        instruction.status = CustomerInstruction.Status.NACHWEIS_VORHANDEN;
        entityManager.flush();
        return handoff(instruction);
    }

    // Company closes an open case without eligible person (customer-instruction spec, D13). Uses the
    // revision like reassignment; a repeat of the same request returns the same handoff. The
    // seller's sales movement stays untouched.
    @Transactional
    public PilotHandoff closeWithoutEligiblePerson(Long companyId, Long caseId, long expectedRevision, String reason,
            String actor) {
        String text = validateReason(reason, actor);
        CustomerInstruction instruction = find(lockCompany(companyId), caseId);
        rejectCorrected(instruction);
        if (instruction.status == CustomerInstruction.Status.KEINE_BERECHTIGTE_PERSON) {
            if (Objects.equals(instruction.closedFromRevision, expectedRevision)
                    && instruction.closeReason.equals(text) && actor.equals(instruction.closedBy)) {
                return handoff(instruction);
            }
            throw new ApiException(409, "Die Einschulung wurde bereits abgeschlossen.");
        }
        if (instruction.confirmedAt != null) {
            throw new ApiException(409, "Die bestätigte Einschulung kann nicht mehr abgeschlossen werden.");
        }
        checkRevision(instruction, expectedRevision);
        // Ownership changes take the company lock. Training changes take the partner lock.
        var candidates = ownersInArea(instruction.company, instruction.specialistArea, LockModeType.PESSIMISTIC_WRITE);
        candidates.forEach(entityManager::refresh);
        entityManager.refresh(instruction.specialistArea);
        if (candidates.stream().anyMatch(p -> trainingService.eligibleForInstruction(p, instruction.specialistArea))) {
            throw new ApiException(409, "Es gibt noch einen berechtigten Partner in diesem Fachbereich.");
        }
        instruction.closedFromRevision = expectedRevision;
        instruction.closedAt = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        instruction.closedBy = actor;
        instruction.closeReason = text;
        instruction.status = CustomerInstruction.Status.KEINE_BERECHTIGTE_PERSON;
        entityManager.flush();
        return handoff(instruction);
    }

    public record PilotCorrection(Long companyId, String serviceKey, Instant correctedAt, String reason, String actor) {
    }

    // performedOn is the day of the instruction from the proof; original.completedAt is only the time of the
    // confirmation or closing. null for closed cases and synthetic confirmations without a proof.
    public record PilotResult(PilotHandoff original, LocalDate performedOn, PilotCorrection correction) {
    }

    // Hand-over to the commission ledger (task 2.5, agreed with Tobias on 22.12.2026): every finished order
    // case of the company with its correction, in a fixed order. The consumer fetches and stores company,
    // service key and kind uniquely in its own transaction. No cursor, because a correction can follow
    // much later for an old case.
    // ponytail: returns all finished cases on every call; filter by the consumer's keys once volumes matter.
    @Transactional
    public List<PilotResult> results(Long companyId) {
        if (!pilotMode()) {
            return List.of();
        }
        List<CustomerInstruction> finished = CustomerInstruction.list("company.id = ?1 and orderReference > 0 "
                + "and positionReference < 0 and (confirmedAt is not null or closedAt is not null) order by id", companyId);
        Map<Long, LocalDate> performedOn = InstructionProof.performedOn(finished);
        return finished.stream().map(i -> result(i, performedOn.get(i.id))).toList();
    }

    private static PilotResult result(CustomerInstruction instruction, LocalDate performedOn) {
        return new PilotResult(handoff(instruction), performedOn,
                instruction.correctedAt == null ? null : correction(instruction));
    }

    @Transactional
    public Optional<PilotResult> result(Long companyId, Long caseId) {
        CustomerInstruction instruction = find(lockCompany(companyId), caseId);
        if (instruction.confirmedAt == null && instruction.closedAt == null) {
            return Optional.empty();
        }
        return Optional.of(result(instruction, InstructionProof.performedOn(List.of(instruction)).get(caseId)));
    }

    @Transactional
    public PilotCorrection correctPilot(Long companyId, Long caseId, long expectedRevision, String reason, String actor) {
        String text = validateReason(reason, actor);
        CustomerInstruction instruction = find(lockCompany(companyId), caseId);
        if (Objects.equals(instruction.correctedFromRevision, expectedRevision)
                && actor.equals(instruction.correctedBy) && text.equals(instruction.correctionReason)) {
            return correction(instruction);
        }
        rejectCorrected(instruction);
        checkRevision(instruction, expectedRevision);
        if (instruction.confirmedAt == null && instruction.closedAt == null) {
            throw new ApiException(409, "Es liegt noch kein Ergebnis vor.");
        }
        instruction.correctedFromRevision = expectedRevision;
        instruction.correctedAt = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        instruction.correctedBy = actor;
        instruction.correctionReason = text;
        entityManager.flush();
        return correction(instruction);
    }

    private static PilotCorrection correction(CustomerInstruction instruction) {
        return new PilotCorrection(instruction.company.id, serviceKey(instruction), instruction.correctedAt,
                instruction.correctionReason, instruction.correctedBy);
    }

    private static void rejectCorrected(CustomerInstruction instruction) {
        if (instruction.correctedAt != null) {
            throw new ApiException(409, "Das Ergebnis wurde bereits korrigiert.");
        }
    }

    private static String validateReason(String reason, String actor) {
        String text = reason == null ? "" : reason.strip();
        if (!validReason(text)) {
            throw new ApiException(400, "Bitte einen Grund angeben.");
        }
        if (!validReference(actor)) {
            throw new ApiException(400, "Partner und Bearbeiter angeben.");
        }
        return text;
    }

    private static boolean validReason(String text) {
        return text.length() >= 3 && text.length() <= 500 && text.indexOf(0) < 0;
    }

    private static void rejectClosed(CustomerInstruction instruction) {
        if (instruction.status == CustomerInstruction.Status.KEINE_BERECHTIGTE_PERSON) {
            throw new ApiException(409, "Die Einschulung wurde ohne berechtigte Person abgeschlossen.");
        }
    }

    private static void requireAssignee(CustomerInstruction instruction, Long partnerId) {
        if (instruction.assignedPartner == null || !Objects.equals(instruction.assignedPartner.id, partnerId)) {
            throw new ApiException(404, "Einschulung nicht gefunden.");
        }
    }

    private void checkConfirmationAllowed(CustomerInstruction instruction, long expectedRevision, Long partnerId) {
        rejectClosed(instruction);
        checkRevision(instruction, expectedRevision);
        if (instruction.confirmedAt != null) {
            throw new ApiException(409, "Die Einschulung wurde bereits bestätigt.");
        }
        Partner partner = lockPartner(instruction.company, partnerId);
        entityManager.refresh(partner);
        entityManager.refresh(instruction.specialistArea);
        if (!trainingService.eligibleForInstruction(partner, instruction.specialistArea)) {
            throw new ApiException(409, "Die Einschulungsberechtigung muss erneut geprüft werden.");
        }
    }

    private static boolean validReference(String value) {
        return value != null && !value.isBlank() && value.length() <= 255
                && value.chars().noneMatch(Character::isISOControl);
    }

    private static PilotHandoff handoff(CustomerInstruction instruction) {
        if (instruction.status == CustomerInstruction.Status.KEINE_BERECHTIGTE_PERSON) {
            return new PilotHandoff(instruction.company.id, serviceKey(instruction), Math.abs(instruction.orderReference),
                    Math.abs(instruction.positionReference), null, instruction.closedAt, instruction.status,
                    Outcome.KEINE_BERECHTIGTE_PERSON, instruction.closeReason);
        }
        return new PilotHandoff(instruction.company.id, serviceKey(instruction),
                Math.abs(instruction.orderReference), Math.abs(instruction.positionReference), instruction.assignedPartner.id,
                instruction.confirmedAt, instruction.status, Outcome.DURCHGEFUEHRT, null);
    }

    private CompanyProfile lockCompany(Long companyId) {
        CompanyProfile company = companyId == null ? null : CompanyProfile.findById(companyId);
        if (company == null) {
            throw new ApiException(404, "Firma nicht gefunden.");
        }
        specialistAreaService.lockCompany(company);
        return company;
    }

    private Partner lockPartner(CompanyProfile company, Long partnerId) {
        Partner partner = Partner.find("id = ?1 and company = ?2", partnerId, company)
                .withLock(LockModeType.PESSIMISTIC_WRITE).firstResult();
        if (partner == null) {
            throw new ApiException(404, "Partner nicht gefunden.");
        }
        return partner;
    }

    private static CustomerInstruction find(CompanyProfile company, Long caseId) {
        CustomerInstruction result = CustomerInstruction.find("id = ?1 and company = ?2", caseId, company).firstResult();
        if (result == null) {
            throw new ApiException(404, "Einschulung nicht gefunden.");
        }
        return result;
    }

    private static void assign(CustomerInstruction instruction, Partner partner, String actor, String reason) {
        instruction.assignedPartner = partner;
        instruction.status = CustomerInstruction.Status.ZUGETEILT;
        InstructionAssignment history = new InstructionAssignment();
        history.instruction = instruction;
        history.partner = partner;
        history.assignedBy = actor;
        history.reason = reason;
        history.persist();
    }

    private static void checkRevision(CustomerInstruction instruction, long expected) {
        if (instruction.revision != expected) {
            throw new ApiException(409, "Die Zuteilung wurde geändert. Bitte erneut laden.");
        }
    }

    private static boolean positive(Long value) {
        return value != null && value > 0;
    }

    private static String serviceKey(CustomerInstruction instruction) {
        if (instruction.positionReference < 0) {
            return "order-test:" + instruction.orderReference + ":" + -instruction.positionReference;
        }
        return instruction.orderReference < 0
                ? "stored-test:" + -instruction.orderReference + ":" + instruction.positionReference
                : instruction.orderReference + ":" + instruction.positionReference;
    }

    private static Assignment dto(CustomerInstruction instruction) {
        return new Assignment(instruction.id, serviceKey(instruction),
                instruction.seller.id, instruction.assignedPartner == null ? null : instruction.assignedPartner.id,
                instruction.status, instruction.revision);
    }
}
