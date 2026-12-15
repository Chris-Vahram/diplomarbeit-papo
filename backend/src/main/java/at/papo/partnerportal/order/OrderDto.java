package at.papo.partnerportal.order;

import at.papo.partnerportal.commission.CommissionRecord;
import at.papo.partnerportal.customer.KundeDto;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record OrderDto(
        Long id,
        LocalDate orderDate,
        Long partnerId,
        String partnerName,
        // Live customer for scoping and links; name and addresses of the order come from customer.
        KundeDto kunde,
        OrderCustomerDto customer,
        PriceZone priceZone,
        OrderStatus status,
        BigDecimal orderValue,
        BigDecimal netValue,
        BigDecimal taxValue,
        List<OrderItemDto> items,
        BigDecimal commissionPercentUsed,
        BigDecimal commissionValue,
        boolean seenByCompany,
        OrderOrigin origin,
        // Only on create/status responses: what happened to the customer mail of this event
        // (order-emails spec); absent in lists.
        @JsonInclude(JsonInclude.Include.NON_NULL) String customerEmailNotice,
        // Only in company responses and only for confirmed portal orders (order-confirmation-with-legal-consent D8).
        @JsonInclude(JsonInclude.Include.NON_NULL) OrderConfirmationDto confirmation
) {
    public static OrderDto from(Order order, CommissionRecord commission) {
        return new OrderDto(order.id, order.orderDate, order.partner.id, order.partner.displayName(),
                KundeDto.from(order.kunde), OrderCustomerDto.from(order), order.priceZone, order.status, order.orderValue,
                order.netValue, order.taxValue,
                order.items.stream().map(OrderItemDto::from).toList(),
                commission != null ? commission.commissionPercentUsed : null,
                commission != null ? commission.commissionValue : null,
                order.seenByCompany, order.origin, null, null);
    }

    public OrderDto withNotice(String notice) {
        return new OrderDto(id, orderDate, partnerId, partnerName, kunde, customer, priceZone, status, orderValue, netValue, taxValue, items,
                commissionPercentUsed, commissionValue, seenByCompany, origin, notice, confirmation);
    }

    public OrderDto withConfirmation(OrderConfirmationDto value) {
        return new OrderDto(id, orderDate, partnerId, partnerName, kunde, customer, priceZone, status, orderValue, netValue, taxValue, items,
                commissionPercentUsed, commissionValue, seenByCompany, origin, customerEmailNotice, value);
    }
}
