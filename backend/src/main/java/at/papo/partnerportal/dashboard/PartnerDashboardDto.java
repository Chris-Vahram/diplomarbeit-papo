package at.papo.partnerportal.dashboard;

import at.papo.partnerportal.order.OrderDto;
import at.papo.partnerportal.order.OwnPurchaseService;

import java.math.BigDecimal;
import java.util.List;

public record PartnerDashboardDto(
        BigDecimal totalCommission,
        BigDecimal totalRevenue,
        long fulfilledOrderCount,
        long enabledProductCount,
        long totalProductCount,
        List<OrderDto> latestOrders,
        // Fulfilled own orders ("Eigenbestellungen"), excluded from the totals above, and the
        // own-discount progress (partner-own-order).
        long ownOrderCount,
        BigDecimal ownOrderValue,
        OwnPurchaseService.ProgressDto ownPurchase
) {
}
