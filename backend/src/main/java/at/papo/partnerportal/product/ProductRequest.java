package at.papo.partnerportal.product;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;

// extend-article-master: netPrice is the AT net master value; gross is derived (article-tax spec).
public record ProductRequest(
        String articleNumber,
        @NotBlank(message = "Name ist erforderlich.") String name,
        @NotNull(message = "Nettopreis ist erforderlich.")
        @DecimalMin(value = "0.0", message = "Preis darf nicht negativ sein.") BigDecimal netPrice,
        // Optional; null means 20 % on create and "unchanged" on update (article-tax spec).
        BigDecimal taxRatePercent,
        @DecimalMin(value = "0.0", message = "Preis darf nicht negativ sein.") BigDecimal netPriceDe,
        BigDecimal taxRateDe,
        BigDecimal pp,
        BigDecimal qp,
        String productGroup,
        String description,
        Boolean available,
        String category,
        String imageUrl,
        Long categoryId,
        Long specialistAreaId,
        // Null = no commission model ("keines").
        Long commissionModelId,
        @Pattern(regexp = "OFFEN|JA|NEIN", message = "Für „Besitz qualifiziert“ bitte Offen, Ja oder Nein wählen.")
        String qualifiesOwnership,
        @Pattern(regexp = "OFFEN|JA|NEIN", message = "Für „Einschulung erforderlich“ bitte Offen, Ja oder Nein wählen.")
        String requiresInstruction
) {
}
