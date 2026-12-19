package at.papo.partnerportal.commission;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.category.SpecialistAreaService;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.security.CurrentCompany;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

// Follows SpecialistAreaService: every write takes the company row lock first, so deactivation
// and new article assignments of one company never interleave.
@ApplicationScoped
public class CommissionModelService {

    public static final String NOT_FOUND = "Provisionsmodell nicht gefunden.";
    public static final String INACTIVE = "Dieses Provisionsmodell ist nicht aktiv.";
    public static final String DUPLICATE = "Dieses Provisionsmodell gibt es schon.";
    private static final Pattern CODE = Pattern.compile("[A-Z0-9_-]{1,30}");

    @Inject
    EntityManager entityManager;

    @Inject
    CurrentCompany currentCompany;

    @Inject
    SpecialistAreaService specialistAreaService;

    public List<CommissionModelDto> list() {
        return CommissionModel.<CommissionModel>find("company = ?1 order by code", currentCompany.resolve())
                .list().stream().map(CommissionModelDto::from).toList();
    }

    @Transactional
    public CommissionModelDto create(CommissionModelRequest request) {
        CompanyProfile company = currentCompany.resolve();
        specialistAreaService.lockCompany(company);
        CommissionModel model = new CommissionModel();
        model.company = company;
        apply(model, request, company);
        model.active = true;
        try {
            model.persistAndFlush();
        } catch (PersistenceException exception) {
            throw new ApiException(409, DUPLICATE);
        }
        return CommissionModelDto.from(model);
    }

    @Transactional
    public CommissionModelDto update(Long id, CommissionModelRequest request) {
        CompanyProfile company = currentCompany.resolve();
        specialistAreaService.lockCompany(company);
        CommissionModel model = findOwn(company, id);
        apply(model, request, company);
        if (request.active() != null) {
            model.active = request.active();
        }
        return CommissionModelDto.from(model);
    }

    public CommissionModel findOwn(CompanyProfile company, Long id) {
        CommissionModel model = id == null ? null
                : CommissionModel.find("id = ?1 and company = ?2", id, company).firstResult();
        if (model == null) {
            throw new ApiException(404, NOT_FOUND);
        }
        return model;
    }

    // For article writes and imports: the caller holds the company row lock. An inactive model may
    // stay on an article that already has it, but is never newly assigned.
    public CommissionModel findForAssignment(CompanyProfile company, Long id, CommissionModel current) {
        if (id == null) {
            return null;
        }
        CommissionModel model = CommissionModel.find("id = ?1 and company = ?2", id, company).firstResult();
        if (model == null) {
            throw new ApiException(400, NOT_FOUND);
        }
        entityManager.refresh(model);
        if (!model.active && (current == null || !current.id.equals(model.id))) {
            throw new ApiException(400, INACTIVE);
        }
        return model;
    }

    private static void apply(CommissionModel model, CommissionModelRequest request, CompanyProfile company) {
        String code = request.code() == null ? "" : request.code().strip().toUpperCase(Locale.ROOT);
        if (!CODE.matcher(code).matches()) {
            throw new ApiException(400, "Kürzel: 1 bis 30 Buchstaben, Ziffern, Bindestrich oder Unterstrich.");
        }
        String name = request.name() == null ? "" : request.name().strip();
        if (name.isEmpty() || name.length() > 255) {
            throw new ApiException(400, "Name ist erforderlich (höchstens 255 Zeichen).");
        }
        Long ownId = model.id == null ? -1L : model.id;
        if (CommissionModel.count("company = ?1 and code = ?2 and id <> ?3", company, code, ownId) > 0) {
            throw new ApiException(409, DUPLICATE);
        }
        model.code = code;
        model.name = name;
        model.ownDiscountThresholdPp = threshold(request.ownDiscountThresholdPp());
    }

    // "Eigenrabatt ab kumulierten PP": empty or >= 0 with at most two decimals.
    private static java.math.BigDecimal threshold(java.math.BigDecimal value) {
        if (value == null) {
            return null;
        }
        if (value.signum() < 0) {
            throw new ApiException(400, "Die Schwelle darf nicht negativ sein.");
        }
        if (value.stripTrailingZeros().scale() > 2 || value.compareTo(new java.math.BigDecimal("9999999999.99")) > 0) {
            throw new ApiException(400, "Bitte eine Schwelle mit höchstens zwei Nachkommastellen angeben.");
        }
        return value.setScale(2, java.math.RoundingMode.UNNECESSARY);
    }
}
