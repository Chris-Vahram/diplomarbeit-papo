package at.papo.partnerportal.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

// kundeId must name an existing customer of the calling partner; new customers are created only
// through the creation dialog (add-customer-double-opt-in D10). Checked in OrderService.
public record OrderRequest(
        Long kundeId,
        @NotEmpty(message = "Bestellung muss mindestens einen Artikel enthalten.")
        List<@Valid OrderItemRequest> items,
        // Mandatory legal confirmation (order-confirmation-with-legal-consent); checked in OrderService.
        OrderConfirmationRequest confirmation
) {
}
