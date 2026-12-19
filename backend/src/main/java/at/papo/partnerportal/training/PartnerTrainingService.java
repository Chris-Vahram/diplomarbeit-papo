package at.papo.partnerportal.training;

import at.papo.partnerportal.category.SpecialistArea;
import at.papo.partnerportal.category.SpecialistAreaService;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.partner.PartnerService;
import at.papo.partnerportal.training.PartnerTraining.Kind;
import at.papo.partnerportal.training.PartnerOwnershipService.OwnershipDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

// Company maintenance of trainings (add-partner-training-model D2, D3, D7). Every lookup is
// scoped to the current company via PartnerService.findOrThrow; writes lock the partner row.
@ApplicationScoped
public class PartnerTrainingService {

    public enum State { KEINE, GRUNDSCHULUNG, AKTUELL }

    public record EventRequest(Long specialistAreaId, String kind, LocalDate trainedOn) {
    }

    public record EventDto(Long id, Long areaId, String areaCode, Kind kind, LocalDate trainedOn, Instant createdAt) {
        static EventDto from(PartnerTraining event) {
            return new EventDto(event.id, event.specialistArea.id, event.specialistArea.code, event.kind,
                    event.trainedOn, event.createdAt);
        }
    }

    public record AreaRow(Long areaId, String code, String name, boolean active, State state,
            LocalDate lastBasicTraining, LocalDate lastRepetition, int activeOwnerships,
            boolean entitled, String missingCondition) {
    }

    public record Matrix(List<AreaRow> areas, List<EventDto> events, List<OwnershipDto> ownerships) {
    }

    static final ZoneId ZONE = ZoneId.of("Europe/Vienna");
    static final String BASIC_FIRST = "Zuerst eine Grundschulung eintragen.";
    static final String BASIC_NEEDED = "Diese Grundschulung wird von einer Wiederholung gebraucht. "
            + "Zuerst die Wiederholung löschen.";

    @Inject
    PartnerService partnerService;

    @Inject
    PartnerOwnershipService ownershipService;

    @Inject
    EntityManager entityManager;

    @Inject
    JsonWebToken jwt;

    // D3: the crown needs a repetition within the last 365 days; exactly 365 days counts as
    // within (assumption, open question Q4).
    static State state(LocalDate lastBasic, LocalDate lastRepetition, LocalDate today) {
        if (lastBasic == null) {
            return State.KEINE;
        }
        return lastRepetition != null && !lastRepetition.isBefore(today.minusDays(365))
                ? State.AKTUELL : State.GRUNDSCHULUNG;
    }

    @Transactional
    public Matrix matrix(Long partnerId) {
        return matrixForPartner(partnerService.findOrThrow(partnerId));
    }

    boolean eligibleForInstruction(Partner partner, SpecialistArea area) {
        return matrixForPartner(partner).areas().stream()
                .anyMatch(row -> row.areaId().equals(area.id) && row.entitled());
    }

    private Matrix matrixForPartner(Partner partner) {
        List<PartnerTraining> events = PartnerTraining
                .<PartnerTraining>find("partner = ?1 order by trainedOn desc, id desc", partner).list();
        LocalDate today = LocalDate.now(ZONE);
        List<OwnershipDto> ownerships = ownershipService.listForPartner(partner);
        // D6: every active Fachbereich of the company plus inactive ones that still hold data.
        List<AreaRow> rows = SpecialistArea.<SpecialistArea>find("company = ?1 order by code", partner.company)
                .stream()
                .map(area -> {
                    LocalDate basic = latest(events, area, Kind.GRUNDSCHULUNG);
                    LocalDate repetition = latest(events, area, Kind.WIEDERHOLUNG);
                    var areaOwnerships = ownerships.stream().filter(o -> o.areaId().equals(area.id)).toList();
                    int active = (int) areaOwnerships.stream()
                            .filter(o -> o.endedOn() == null && !o.since().isAfter(today)).count();
                    boolean valid = areaOwnerships.stream().anyMatch(o -> o.endedOn() == null
                            && !o.since().isAfter(today) && !o.reviewRequired());
                    String missing = !partner.active ? "Partner ist deaktiviert."
                            : !area.active ? "Fachbereich ist deaktiviert."
                            : basic == null ? "Grundschulung fehlt."
                            : valid ? null : active > 0 ? "Warenbesitz muss geprüft werden."
                            : "Aktiver qualifizierender Warenbesitz fehlt.";
                    return area.active || basic != null || !areaOwnerships.isEmpty()
                            ? new AreaRow(area.id, area.code, area.name, area.active,
                                    state(basic, repetition, today), basic, repetition, active, missing == null, missing)
                            : null;
                })
                .filter(Objects::nonNull)
                .toList();
        return new Matrix(rows, events.stream().map(EventDto::from).toList(), ownerships);
    }

    @Transactional
    public EventDto record(Long partnerId, EventRequest request) {
        Partner partner = lockPartner(partnerId);
        if (request == null || request.specialistAreaId() == null) {
            throw new ApiException(400, "Bitte einen Fachbereich wählen.");
        }
        Kind kind = parseKind(request.kind());
        LocalDate trainedOn = request.trainedOn();
        if (trainedOn == null) {
            throw new ApiException(400, "Bitte das Schulungsdatum angeben.");
        }
        if (trainedOn.isAfter(LocalDate.now(ZONE))) {
            throw new ApiException(400, "Das Schulungsdatum darf nicht in der Zukunft liegen.");
        }
        SpecialistArea area = SpecialistArea.find("id = ?1 and company = ?2", request.specialistAreaId(),
                partner.company).withLock(LockModeType.PESSIMISTIC_READ).firstResult();
        if (area == null) {
            throw new ApiException(404, SpecialistAreaService.NOT_FOUND);
        }
        if (!area.active) {
            throw new ApiException(400, SpecialistAreaService.INACTIVE);
        }
        // D2 invariant (assumption, Q9): a repetition needs a basic training on or before its date.
        if (kind == Kind.WIEDERHOLUNG && PartnerTraining.count(
                "partner = ?1 and specialistArea = ?2 and kind = ?3 and trainedOn <= ?4",
                partner, area, Kind.GRUNDSCHULUNG, trainedOn) == 0) {
            throw new ApiException(400, BASIC_FIRST);
        }
        PartnerTraining event = new PartnerTraining();
        event.company = partner.company;
        event.partner = partner;
        event.specialistArea = area;
        event.kind = kind;
        event.trainedOn = trainedOn;
        event.createdBy = jwt.getSubject();
        event.persist();
        return EventDto.from(event);
    }

    @Transactional
    public void delete(Long partnerId, Long eventId) {
        Partner partner = lockPartner(partnerId);
        PartnerTraining event = PartnerTraining.find("id = ?1 and partner = ?2 and company = ?3",
                eventId, partner, partner.company).firstResult();
        if (event == null) {
            throw new ApiException(404, "Schulung nicht gefunden.");
        }
        if (event.kind == Kind.GRUNDSCHULUNG) {
            // Same invariant as on recording: after the deletion every repetition must still have a
            // basic training on or before its date, i.e. the earliest remaining basic training may
            // not be later than the earliest repetition.
            List<PartnerTraining> others = PartnerTraining.<PartnerTraining>find(
                    "partner = ?1 and specialistArea = ?2 and id <> ?3", partner, event.specialistArea, event.id)
                    .list();
            LocalDate firstRepetition = earliest(others, Kind.WIEDERHOLUNG);
            LocalDate firstBasic = earliest(others, Kind.GRUNDSCHULUNG);
            if (firstRepetition != null && (firstBasic == null || firstBasic.isAfter(firstRepetition))) {
                throw new ApiException(409, BASIC_NEEDED);
            }
        }
        event.delete();
    }

    private Partner lockPartner(Long partnerId) {
        Partner partner = partnerService.findOrThrow(partnerId);
        entityManager.lock(partner, LockModeType.PESSIMISTIC_WRITE);
        return partner;
    }

    private static Kind parseKind(String value) {
        try {
            return Kind.valueOf(value == null ? "" : value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ApiException(400, "Art muss Grundschulung oder Wiederholung sein.");
        }
    }

    private static LocalDate latest(List<PartnerTraining> events, SpecialistArea area, Kind kind) {
        return events.stream()
                .filter(event -> event.kind == kind && event.specialistArea.id.equals(area.id))
                .map(event -> event.trainedOn).max(Comparator.naturalOrder()).orElse(null);
    }

    private static LocalDate earliest(List<PartnerTraining> events, Kind kind) {
        return events.stream().filter(event -> event.kind == kind)
                .map(event -> event.trainedOn).min(Comparator.naturalOrder()).orElse(null);
    }
}
