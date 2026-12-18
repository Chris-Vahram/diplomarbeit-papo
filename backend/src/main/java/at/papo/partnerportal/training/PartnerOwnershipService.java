package at.papo.partnerportal.training;

import at.papo.partnerportal.category.SpecialistAreaService;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.partner.PartnerService;
import at.papo.partnerportal.product.Product;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@ApplicationScoped
public class PartnerOwnershipService {

    public record RecordRequest(
            @NotNull(message = "Bitte einen Artikel wählen.") Long productId,
            @NotNull(message = "Bitte den Beginn angeben.") LocalDate since,
            @NotBlank(message = "Bitte eine Belegreferenz angeben.")
            @Size(max = 255, message = "Die Belegreferenz darf höchstens 255 Zeichen lang sein.")
            @Pattern(regexp = "[^\\p{Cntrl}]+", message = "Die Belegreferenz darf keine Steuerzeichen enthalten.")
            String proofReference) {
    }

    public record EndRequest(@NotNull(message = "Bitte das Ende angeben.") LocalDate endedOn) {
    }

    public record OwnershipDto(Long id, Long productId, String articleNumber, String productName, Long areaId, String areaCode,
            LocalDate since, LocalDate endedOn, String proofReference, String status, boolean reviewRequired) {
        static OwnershipDto from(PartnerOwnership ownership) {
            return new OwnershipDto(ownership.id, ownership.product.id, ownership.product.articleNumber, ownership.product.name,
                    ownership.specialistArea.id, ownership.specialistArea.code, ownership.since,
                    ownership.endedOn, ownership.proofReference, ownership.endedOn == null ? "AKTIV" : "BEENDET",
                    ownership.endedOn == null && (ownership.reviewRequiredAt != null
                            || !Boolean.TRUE.equals(ownership.product.qualifiesOwnership)
                            || ownership.product.specialistArea == null
                            || !ownership.specialistArea.id.equals(ownership.product.specialistArea.id)
                            || !ownership.specialistArea.active));
        }
    }

    @Inject PartnerService partnerService;
    @Inject SpecialistAreaService specialistAreaService;
    @Inject JsonWebToken jwt;

    @Transactional
    public List<OwnershipDto> list(Long partnerId) {
        return listForPartner(partnerService.findOrThrow(partnerId));
    }

    List<OwnershipDto> listForPartner(Partner partner) {
        return PartnerOwnership.<PartnerOwnership>find(
                "select o from PartnerOwnership o join fetch o.product join fetch o.specialistArea "
                        + "where o.partner = ?1 and o.company = ?2 order by o.since desc, o.id desc",
                partner, partner.company).list().stream().map(OwnershipDto::from).toList();
    }

    @Transactional
    public OwnershipDto record(Long partnerId, RecordRequest request) {
        Partner partner = partnerService.findOrThrow(partnerId);
        // Same lock as catalog writes. The qualification check and active-record check share this lock.
        specialistAreaService.lockCompany(partner.company);
        if (request.since().getYear() < 1) {
            throw new ApiException(400, "Bitte ein gültiges Beginndatum angeben.");
        }
        if (request.since().isAfter(today())) {
            throw new ApiException(400, "Der Beginn darf nicht in der Zukunft liegen.");
        }
        Product product = Product.find("select p from Product p left join fetch p.specialistArea "
                + "where p.id = ?1 and p.company = ?2", request.productId(), partner.company).firstResult();
        if (product == null) {
            throw new ApiException(404, "Artikel nicht gefunden.");
        }
        if (!Boolean.TRUE.equals(product.qualifiesOwnership) || product.specialistArea == null
                || !product.specialistArea.active) {
            throw new ApiException(400, "Der Artikel qualifiziert in keinem aktiven Fachbereich für Warenbesitz.");
        }
        if (PartnerOwnership.count("company = ?1 and partner = ?2 and product = ?3 and endedOn is null",
                partner.company, partner, product) > 0) {
            throw new ApiException(409, "Für diesen Artikel besteht bereits ein aktiver Warenbesitz.");
        }

        PartnerOwnership ownership = new PartnerOwnership();
        ownership.company = partner.company;
        ownership.partner = partner;
        ownership.product = product;
        ownership.specialistArea = product.specialistArea;
        ownership.since = request.since();
        ownership.proofReference = request.proofReference().strip();
        ownership.createdBy = jwt.getSubject();
        ownership.persist();
        return OwnershipDto.from(ownership);
    }

    @Transactional
    public OwnershipDto end(Long partnerId, Long ownershipId, EndRequest request) {
        Partner partner = partnerService.findOrThrow(partnerId);
        specialistAreaService.lockCompany(partner.company);
        PartnerOwnership ownership = PartnerOwnership.find("id = ?1 and partner = ?2 and company = ?3",
                ownershipId, partner, partner.company).firstResult();
        if (ownership == null) {
            throw new ApiException(404, "Warenbesitz nicht gefunden.");
        }
        if (ownership.endedOn != null) {
            throw new ApiException(409, "Der Warenbesitz ist bereits beendet.");
        }
        LocalDate endedOn = request.endedOn();
        if (endedOn.isBefore(ownership.since) || endedOn.isAfter(today())) {
            throw new ApiException(400, "Das Ende muss zwischen Beginn und heute liegen.");
        }
        ownership.endedOn = endedOn;
        ownership.endedAt = Instant.now();
        ownership.endedBy = jwt.getSubject();
        return OwnershipDto.from(ownership);
    }

    private static LocalDate today() {
        return LocalDate.now(PartnerTrainingService.ZONE);
    }
}
