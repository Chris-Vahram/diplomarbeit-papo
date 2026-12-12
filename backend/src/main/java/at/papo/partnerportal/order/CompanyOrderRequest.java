package at.papo.partnerportal.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

// Manual order creation by the company on a partner's behalf (order-management spec).
// Same kundeId rule as OrderRequest, plus an explicit partnerId since the company (unlike a
// partner) isn't scoped to a single partner already.
public record CompanyOrderRequest(
        @NotNull(message = "Partner ist erforderlich.") Long partnerId,
        Long kundeId,
        @NotEmpty(message = "Bestellung muss mindestens einen Artikel enthalten.")
        List<@Valid OrderItemRequest> items,
        OrderConfirmationRequest confirmation
) {
    public OrderRequest toOrderRequest() {
        return new OrderRequest(kundeId, items, confirmation);
    }
}
