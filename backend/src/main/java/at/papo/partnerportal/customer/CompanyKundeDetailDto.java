package at.papo.partnerportal.customer;

import at.papo.partnerportal.doi.CustomerAuthorization;
import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.order.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

// Company detail of one end customer (company-endcustomer-overview D3). authorization is null for
// legacy and shop customers; orders are newest first. The login subject of the last change is
// only sent to the company.
public record CompanyKundeDetailDto(
        KundeDto customer,
        Long partnerId,
        String partnerName,
        String partnerNumber,
        boolean partnerActive,
        Authorization authorization,
        List<OrderRow> orders,
        String lastChangedBySubject
) {
    public record Authorization(Instant confirmedAt, String authorizationTextVersion, String privacyVersion,
                                String withdrawalVersion, String termsVersion) {
    }

    public record OrderRow(Long id, LocalDate orderDate, OrderStatus status, BigDecimal orderValue) {
    }

    public static CompanyKundeDetailDto from(Kunde kunde, CustomerAuthorization authorization, List<Order> orders) {
        CompanyKundeDto row = CompanyKundeDto.from(kunde, orders.isEmpty() ? null : orders.get(0).orderDate);
        return new CompanyKundeDetailDto(row.customer(), row.partnerId(), row.partnerName(), row.partnerNumber(),
                row.partnerActive(),
                authorization == null ? null : new Authorization(authorization.confirmedAt,
                        authorization.authorizationTextVersion, authorization.privacyVersion,
                        authorization.withdrawalVersion, authorization.termsVersion),
                orders.stream().map(o -> new OrderRow(o.id, o.orderDate, o.status, o.orderValue)).toList(),
                kunde.lastChangedBySubject);
    }
}
