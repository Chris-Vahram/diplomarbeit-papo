package at.papo.partnerportal.category;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.security.CurrentCompany;
import at.papo.partnerportal.training.PartnerOwnership;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceException;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

// Mirrors CategoryService: every write takes the company row lock first (same order as article
// writes), so deactivation and new assignments of one company never interleave.
@ApplicationScoped
public class SpecialistAreaService {

    public static final String NOT_FOUND = "Fachbereich nicht gefunden.";
    public static final String INACTIVE = "Fachbereich ist deaktiviert.";
    private static final Pattern CODE = Pattern.compile("[A-Za-z0-9]{1,10}");

    @Inject
    EntityManager entityManager;

    @Inject
    CurrentCompany currentCompany;

    public List<SpecialistAreaDto> list() {
        return SpecialistArea.<SpecialistArea>find("company = ?1 order by code", currentCompany.resolve())
                .list().stream().map(SpecialistAreaDto::from).toList();
    }

    @Transactional
    public SpecialistAreaDto create(SpecialistAreaRequest request) {
        CompanyProfile company = currentCompany.resolve();
        lockCompany(company);
        SpecialistArea area = new SpecialistArea();
        area.company = company;
        apply(area, request, company);
        area.active = true;
        try {
            area.persistAndFlush();
        } catch (PersistenceException exception) {
            throw new ApiException(409, "Dieses Kürzel ist bereits vergeben.");
        }
        return SpecialistAreaDto.from(area);
    }

    @Transactional
    public SpecialistAreaDto update(Long id, SpecialistAreaRequest request) {
        CompanyProfile company = currentCompany.resolve();
        lockCompany(company);
        SpecialistArea area = SpecialistArea.find("id = ?1 and company = ?2", id, company).firstResult();
        if (area == null) {
            throw new ApiException(404, NOT_FOUND);
        }
        apply(area, request, company);
        if (request.active() != null) {
            if (area.active && !request.active()) {
                PartnerOwnership.update("reviewRequiredAt = ?1 where company = ?2 and specialistArea = ?3 "
                        + "and endedOn is null and reviewRequiredAt is null", java.time.Instant.now(), company, area);
            }
            area.active = request.active();
        }
        return SpecialistAreaDto.from(area);
    }

    // For article writes and imports: the caller already holds the company row lock, so the
    // returned state cannot change before the assignment is persisted.
    public SpecialistArea findForAssignment(CompanyProfile company, Long id, SpecialistArea current) {
        if (id == null) {
            return null;
        }
        SpecialistArea area = SpecialistArea.find("id = ?1 and company = ?2", id, company).firstResult();
        if (area == null) {
            throw new ApiException(400, NOT_FOUND);
        }
        entityManager.refresh(area);
        if (!area.active && (current == null || !current.id.equals(area.id))) {
            throw new ApiException(400, INACTIVE);
        }
        return area;
    }

    // Active Fachbereich by code for imports; null when unknown, inactive or of another company.
    public SpecialistArea findActiveByCode(CompanyProfile company, String code) {
        SpecialistArea area = SpecialistArea.find("company = ?1 and code = ?2", company,
                code.strip().toUpperCase(Locale.ROOT)).firstResult();
        if (area == null) {
            return null;
        }
        entityManager.refresh(area);
        return area.active ? area : null;
    }

    public void lockCompany(CompanyProfile company) {
        entityManager.lock(entityManager.contains(company) ? company
                : entityManager.find(CompanyProfile.class, company.id), LockModeType.PESSIMISTIC_WRITE);
    }

    private static void apply(SpecialistArea area, SpecialistAreaRequest request, CompanyProfile company) {
        String code = request.code() == null ? "" : request.code().strip();
        if (!CODE.matcher(code).matches()) {
            throw new ApiException(400, "Kürzel: 1 bis 10 Buchstaben oder Ziffern.");
        }
        String name = request.name() == null ? "" : request.name().strip();
        if (name.isEmpty() || name.length() > 255) {
            throw new ApiException(400, "Name ist erforderlich (höchstens 255 Zeichen).");
        }
        String upperCode = code.toUpperCase(Locale.ROOT);
        String normalizedName = name.toLowerCase(Locale.ROOT);
        Long ownId = area.id == null ? -1L : area.id;
        if (SpecialistArea.count("company = ?1 and code = ?2 and id <> ?3", company, upperCode, ownId) > 0) {
            throw new ApiException(409, "Dieses Kürzel ist bereits vergeben.");
        }
        if (SpecialistArea.count("company = ?1 and normalizedName = ?2 and id <> ?3", company, normalizedName, ownId) > 0) {
            throw new ApiException(409, "Dieser Name ist bereits vergeben.");
        }
        area.code = upperCode;
        area.name = name;
        area.normalizedName = normalizedName;
    }
}
