package at.papo.partnerportal.commission;

import at.papo.partnerportal.career.CareerLevel;
import at.papo.partnerportal.career.CareerService;
import at.papo.partnerportal.commission.CommissionMovement.Account;
import at.papo.partnerportal.commission.CommissionMovement.Kind;
import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.order.OrderItem;
import at.papo.partnerportal.order.OrderPurpose;
import at.papo.partnerportal.partner.Partner;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@ApplicationScoped
public class CommissionService {

    public static final String SYSTEM = "system";
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    @Inject
    CareerService careerService;

    // One SALE movement per order line (commission-ledger spec, design D5), in the order's
    // transaction: PP and QP x quantity, the sales rate of the partner's current level for the
    // article's commission model (0 without model or rate), amount rounded half-up per line.
    @Transactional
    public BigDecimal bookOrder(Order order, Partner partner) {
        CareerLevel level = partner.careerLevel;
        Map<Long, BigDecimal> rates = careerService.salesPercentByModel(level);
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (OrderItem item : order.items) {
            CommissionModel model = item.product.commissionModel;
            // Own orders: the own discount replaces the commission (partner-own-order D8); PP and QP
            // stay booked so they count for promotion.
            BigDecimal rate = model == null || order.purpose == OrderPurpose.OWN ? BigDecimal.ZERO.setScale(2)
                    : rates.getOrDefault(model.id, BigDecimal.ZERO.setScale(2));
            CommissionMovement movement = new CommissionMovement();
            movement.company = partner.company;
            movement.account = Account.PARTNER;
            movement.partner = partner;
            movement.order = order;
            movement.orderItem = item;
            movement.kind = Kind.SALE;
            movement.pp = points(item.ppSnapshot, item.quantity);
            movement.qp = points(item.qpSnapshot, item.quantity);
            movement.ratePercent = rate;
            movement.amount = lineAmount(movement.pp, rate);
            movement.levelName = level == null ? null : level.name;
            movement.modelCode = item.commissionModelCode;
            movement.createdBy = SYSTEM;
            movement.persist();
            total = total.add(movement.amount);
        }
        return total;
    }

    // Shared with the cart preview (partner-order-cart spec): PP x rate / 100, half-up to cents.
    public static BigDecimal lineAmount(BigDecimal pp, BigDecimal ratePercent) {
        return pp.multiply(ratePercent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal points(BigDecimal perPiece, int quantity) {
        return (perPiece == null ? BigDecimal.ZERO : perPiece).multiply(BigDecimal.valueOf(quantity))
                .setScale(2, RoundingMode.HALF_UP);
    }

    public Optional<OrderCommission> forOrder(Order order) {
        return Optional.ofNullable(forOrders(List.of(order)).get(order.id));
    }

    // One read helper for all views (design D6): movements if an order has any, else the legacy
    // record. Two queries for any number of orders.
    public Map<Long, OrderCommission> forOrders(List<Order> orders) {
        if (orders.isEmpty()) {
            return Map.of();
        }
        Map<Long, OrderCommission> result = new HashMap<>();
        List<CommissionRecord> records = CommissionRecord.list("order in ?1", orders);
        records.forEach(record -> result.put(record.order.id, OrderCommission.fromLegacy(record)));
        CommissionMovement.getEntityManager().createQuery("select m.order.id, sum(m.amount) from CommissionMovement m "
                        + "where m.account = ?1 and m.order in ?2 group by m.order.id", Object[].class)
                .setParameter(1, Account.PARTNER).setParameter(2, orders).getResultList()
                .forEach(row -> result.put((Long) row[0], OrderCommission.fromMovements((BigDecimal) row[1])));
        return result;
    }
}
