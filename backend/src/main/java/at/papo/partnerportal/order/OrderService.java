package at.papo.partnerportal.order;

import at.papo.partnerportal.commission.OrderCommission;
import at.papo.partnerportal.commission.CommissionService;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.customer.CustomerCountry;
import at.papo.partnerportal.customer.DoiStatus;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.customer.KundeOrigin;
import at.papo.partnerportal.customer.KundeService;
import at.papo.partnerportal.customer.OwnCustomerService;
import at.papo.partnerportal.doi.LegalVersions;
import at.papo.partnerportal.enablement.EnablementService;
import at.papo.partnerportal.legal.LegalTextArchive;
import at.papo.partnerportal.legal.OrderConfirmation;
import at.papo.partnerportal.mail.OrderEmailService;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.partner.PartnerService;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.security.CurrentCompany;
import at.papo.partnerportal.training.CustomerInstructionService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@ApplicationScoped
public class OrderService {

    @Inject
    CustomerInstructionService instructionService;

    // Forward-only: submitted -> reviewed -> fulfilled, no skips or reverts (order-management
    // spec). Dashboard/settlement totals count fulfilled orders only, so an allowed revert
    // would retroactively shift already-reported numbers.
    private static final Map<OrderStatus, OrderStatus> NEXT_STATUS = Map.of(
            OrderStatus.SUBMITTED, OrderStatus.REVIEWED,
            OrderStatus.REVIEWED, OrderStatus.FULFILLED
    );

    @Inject
    KundeService kundeService;

    @Inject
    EnablementService enablementService;

    @Inject
    CommissionService commissionService;

    @Inject
    at.papo.partnerportal.career.CareerService careerService;

    @Inject
    OrderEmailService orderEmailService;

    @Inject
    PartnerService partnerService;

    @Inject
    CurrentCompany currentCompany;

    @Inject
    LegalTextArchive legalTextArchive;

    @Inject
    OwnPurchaseService ownPurchaseService;

    static final String OWN_ORDER_NOT_IN_SHOP = "Eigenbestellungen sind im Webshop nicht möglich.";
    static final String OWN_DATA_INCOMPLETE = "Bitte zuerst Ihre Stammdaten ergänzen.";
    static final String OWN_DATA_INCOMPLETE_COMPANY = "Bitte zuerst die Stammdaten des Partners ergänzen.";

    // Who confirms a portal order (order-confirmation-with-legal-consent D1): role and login.
    public record Actor(OrderConfirmation.ActorRole role, String loginSubject, String loginName) {
    }

    // join fetch + distinct: one query instead of 1+N+N+N (items/partner/kunde each
    // loaded per order without it). distinct collapses the duplicate parent rows the
    // items join produces (one row per item) back to one Order per id.
    public List<OrderDto> listForPartner(Partner partner) {
        List<Order> orders = Order.find(
                "select distinct o from Order o join fetch o.items join fetch o.partner join fetch o.kunde "
                        + "where o.partner = ?1 order by o.id desc",
                partner).list();
        Map<Long, OrderCommission> commissionsByOrderId = commissionService.forOrders(orders);
        return orders.stream()
                .map(order -> OrderDto.from(order, commissionsByOrderId.get(order.id)))
                .toList();
    }

    public List<OrderDto> listAll() {
        List<Order> orders = Order.find(
                "select distinct o from Order o join fetch o.items join fetch o.partner join fetch o.kunde "
                        + "where o.partner.company = ?1 order by o.id", currentCompany.resolve()).list();
        Map<Long, OrderCommission> commissionsByOrderId = commissionService.forOrders(orders);
        Map<Long, OrderConfirmation> confirmations = orders.isEmpty() ? Map.of()
                : OrderConfirmation.<OrderConfirmation>list("orderId in ?1", orders.stream().map(o -> o.id).toList())
                        .stream().collect(Collectors.toMap(c -> c.orderId, c -> c));
        return orders.stream()
                .map(order -> OrderDto.from(order, commissionsByOrderId.get(order.id))
                        .withConfirmation(OrderConfirmationDto.from(confirmations.get(order.id)))
                        .withEnteredByLogin(order.enteredByLogin))
                .toList();
    }

    public static List<OrderDto> filter(List<OrderDto> orders, OrderPurpose purpose) {
        return purpose == null ? orders : orders.stream().filter(order -> order.purpose() == purpose).toList();
    }

    public long countUnseen() {
        return Order.count("seenByCompany = false and partner.company = ?1", currentCompany.resolve());
    }

    // Manual order creation by the company (order-management spec): resolves the
    // company-selected partner, then reuses createForPartner unchanged so validation
    // (enablement, availability, commission snapshot) is identical to the partner's own flow.
    @Transactional
    public OrderDto createForPartnerId(Long partnerId, CompanyOrderRequest request, Actor actor) {
        Partner partner = partnerService.findOrThrow(partnerId);
        // FR-23: an inactive partner may not receive new orders, including manual
        // orders created by the company on the partner's behalf.
        if (!partner.active) {
            throw new ApiException(409, "Partner ist inaktiv und kann keine neuen Bestellungen erhalten.");
        }
        return createForPartner(partner, request.toOrderRequest(), actor);
    }

    @Transactional
    public OrderDto createForPartner(Partner partner, OrderRequest request, Actor actor) {
        Kunde kunde = resolveKunde(partner, request);
        // Own order (partner-own-order D5/D11): entered by the partner or by the company on the
        // partner's behalf; complete own master data, no DOI, no confirmation on behalf of a third
        // party. Who entered it is stored on the order.
        if (kunde.origin == KundeOrigin.SELF) {
            boolean company = actor.role() == OrderConfirmation.ActorRole.COMPANY;
            if (!OwnCustomerService.complete(kunde)) {
                throw new ApiException(409, company ? OWN_DATA_INCOMPLETE_COMPANY : OWN_DATA_INCOMPLETE);
            }
            CreatedOrder created = createOrder(partner, kunde, request.items(), OrderOrigin.INTERNAL, actor);
            OrderDto dto = OrderDto.from(created.order(), created.commission());
            return (company ? dto.withEnteredByLogin(created.order().enteredByLogin) : dto)
                    .withNotice(created.customerEmailNotice());
        }
        requireOrderable(kunde);
        requireConfirmation(partner, request.confirmation());
        CreatedOrder created = createOrder(partner, kunde, request.items(), OrderOrigin.INTERNAL, actor);
        OrderConfirmation record = recordConfirmation(created.order(), actor);
        return OrderDto.from(created.order(), created.commission())
                .withConfirmation(actor.role() == OrderConfirmation.ActorRole.COMPANY ? OrderConfirmationDto.from(record) : null)
                .withNotice(created.customerEmailNotice());
    }

    // The new order plus what the create response needs besides it.
    public record CreatedOrder(Order order, OrderCommission commission, String customerEmailNotice) {
    }

    // Shared order-creation core for portal and shop orders (add-shop-guest-checkout design D1):
    // enablement, availability, price/tax snapshots, commission and mail outbox are identical for
    // both origins. Prices always come from the article, never from the caller.
    @Transactional
    public CreatedOrder createOrder(Partner partner, Kunde kunde, List<OrderItemRequest> items, OrderOrigin origin) {
        return createOrder(partner, kunde, items, origin, null);
    }

    // actor: who enters an own order (D11); null for shop orders.
    @Transactional
    public CreatedOrder createOrder(Partner partner, Kunde kunde, List<OrderItemRequest> items, OrderOrigin origin,
            Actor actor) {
        if (!instructionService.lockForOrderPilot(partner)) {
            throw new ApiException(409, "Partner ist inaktiv und kann keine neuen Bestellungen erhalten.");
        }
        boolean own = kunde.origin == KundeOrigin.SELF;
        if (own && (origin != OrderOrigin.INTERNAL || actor == null)) {
            throw new ApiException(400, OWN_ORDER_NOT_IN_SHOP);
        }
        Order order = new Order();
        order.partner = partner;
        order.kunde = kunde;
        order.origin = origin;
        // Derived on the server, never sent by the client (D3).
        order.purpose = own ? OrderPurpose.OWN : OrderPurpose.CUSTOMER;
        if (own) {
            order.enteredByRole = actor.role();
            order.enteredByLogin = actor.loginName() != null ? actor.loginName() : actor.loginSubject();
            order.enteredAt = Instant.now();
        }
        // Rates and threshold state at order time, once before the lines (D7).
        OwnPurchaseService.Rates ownRates = own ? ownPurchaseService.ratesFor(partner) : null;
        order.snapshotCustomer(kunde);
        // Shop orders stay on zone AT (snapshot-order-addresses D3).
        order.priceZone = origin == OrderOrigin.SHOP ? PriceZone.AT : PriceZone.forPortal(kunde);
        // Portal orders were checked against exactly these versions (requireConfirmation) in this
        // transaction; shop orders accept the current texts at checkout.
        order.termsVersion = LegalVersions.terms(partner.company);
        order.withdrawalVersion = LegalVersions.withdrawal(partner.company);
        legalTextArchive.storeCurrent(partner.company);

        for (OrderItemRequest itemRequest : items) {
            Product product = Product.findById(itemRequest.productId());
            // An article of another company is reported like a missing one.
            if (product == null || !product.company.id.equals(partner.company.id)) {
                throw new ApiException(404, "Artikel nicht gefunden.");
            }
            if (!enablementService.isEnabledForPartner(partner, product.id)) {
                throw new ApiException(400, "Artikel \"" + product.name + "\" ist für Sie nicht freigeschaltet.");
            }
            if (!product.available) {
                throw new ApiException(400, "Artikel \"" + product.name + "\" ist derzeit nicht verfügbar.");
            }
            if (order.priceZone == PriceZone.DE && product.netPriceDe == null) {
                throw new ApiException(409, "Für " + product.name + " ist kein Preis für Deutschland hinterlegt.");
            }

            OrderItem item = new OrderItem();
            item.order = order;
            item.product = product;
            item.quantity = itemRequest.quantity();
            item.snapshot(product, order.priceZone);
            if (own) {
                item.applyOwnDiscount(ownRates.rateFor(product.commissionModel));
            }
            order.items.add(item);
        }

        order.applyTotalsFromItems();
        order.persist();
        instructionService.startOrderPilot(order);

        // One provisional SALE movement per line in this transaction (commission-ledger spec): a
        // rejected or rolled-back order books nothing.
        OrderCommission commission = new OrderCommission(commissionService.bookOrder(order, partner), null, true);
        // Outbox rows in the same transaction: a rolled-back order never mails (order-emails spec).
        String notice = orderEmailService.queueForNewOrder(order);
        return new CreatedOrder(order, commission, notice);
    }

    @Transactional
    public OrderDto updateStatus(Long orderId, OrderStatus status) {
        Order order = findOwnOrThrow(orderId);
        OrderStatus current = order.status;
        if (!status.equals(NEXT_STATUS.get(current))) {
            throw new ApiException(400, "Status kann nur schrittweise vorwärts geändert werden "
                    + "(Eingereicht → Geprüft → Abgeschlossen).");
        }
        // Conditional update instead of a full-row flush: of two concurrent transitions only one
        // wins, and a concurrent markSeen cannot write back a stale status (send-order-emails design).
        if (Order.update("status = ?1 where id = ?2 and status = ?3", status, orderId, current) == 0) {
            throw new ApiException(409, "Die Bestellung wurde inzwischen geändert. Bitte die Liste neu laden.");
        }
        Order.getEntityManager().refresh(order);
        // A fulfilled order's QP now count towards the partner's level (design D7).
        if (status == OrderStatus.FULFILLED) {
            careerService.evaluatePromotion(order.partner);
        }
        String notice = status == OrderStatus.FULFILLED ? orderEmailService.queueShipping(order) : null;
        return companyDto(order).withNotice(notice);
    }

    // Flips the unseen flag when the company opens an order's details overlay
    // (order-notifications spec: "opening details" is the seen trigger).
    @Transactional
    public OrderDto markSeen(Long orderId) {
        Order order = findOwnOrThrow(orderId);
        // Targeted update of the flag only, so it never overwrites a concurrent status change.
        Order.update("seenByCompany = true where id = ?1", orderId);
        Order.getEntityManager().refresh(order);
        return companyDto(order);
    }

    // Single-order company response, with the confirmation record if there is one.
    private OrderDto companyDto(Order order) {
        return OrderDto.from(order, commissionService.forOrder(order).orElse(null))
                .withConfirmation(OrderConfirmationDto.from(OrderConfirmation.find("orderId", order.id).firstResult()))
                .withEnteredByLogin(order.enteredByLogin);
    }

    // Company-side lookup: an order of another company is indistinguishable from a missing one.
    public Order findOwnOrThrow(Long orderId) {
        Order order = Order.find("id = ?1 and partner.company = ?2", orderId, currentCompany.resolve()).firstResult();
        if (order == null) {
            throw new ApiException(404, "Bestellung nicht gefunden.");
        }
        return order;
    }

    // New customers are created only through the creation dialog (add-customer-double-opt-in D10).
    private Kunde resolveKunde(Partner partner, OrderRequest request) {
        if (request.kundeId() == null) {
            throw new ApiException(400, "Bitte einen bestehenden Endkunden auswählen.");
        }
        return kundeService.findOwnedOrThrow(partner, request.kundeId());
    }

    // All three ticks and the versions the client displayed (order-confirmation-with-legal-consent
    // D1/D2), shared by partner and company manual orders. Runs after the DOI check.
    private static void requireConfirmation(Partner partner, OrderConfirmationRequest confirmation) {
        if (confirmation == null || !confirmation.allConfirmed()) {
            throw new ApiException(400, "Bitte alle drei Bestätigungen setzen.");
        }
        if (!LegalVersions.terms(partner.company).equals(confirmation.termsVersion())
                || !LegalVersions.withdrawal(partner.company).equals(confirmation.withdrawalVersion())) {
            throw new ApiException(409, "Die Rechtstexte wurden geändert, bitte neu bestätigen.");
        }
    }

    private static OrderConfirmation recordConfirmation(Order order, Actor actor) {
        OrderConfirmation record = new OrderConfirmation();
        record.orderId = order.id;
        record.partnerId = order.partner.id;
        record.kundeId = order.kunde.id;
        record.companyId = order.partner.company == null ? null : order.partner.company.id;
        record.actorRole = actor.role();
        record.loginSubject = actor.loginSubject();
        record.loginName = actor.loginName();
        record.confirmedAt = Instant.now();
        record.foreignAddressConfirmed = true;
        record.withdrawalConfirmed = true;
        record.termsConfirmed = true;
        record.noticeTextVersion = LegalVersions.ORDER_NOTICE_TEXT_VERSION;
        record.termsVersion = order.termsVersion;
        record.withdrawalVersion = order.withdrawalVersion;
        record.persist();
        return record;
    }

    // Order block until DOI confirmation (design D9), for partner and company manual orders.
    // Shop customers have no DOI. A customer confirmed after the reminder lost its address.
    private static void requireOrderable(Kunde kunde) {
        if (kunde.origin != KundeOrigin.SHOP && kunde.doiStatus != DoiStatus.BESTAETIGT) {
            throw new ApiException(409, "Bestellung erst nach Bestätigung durch den Endkunden möglich.");
        }
        if (kunde.address == null) {
            throw new ApiException(409, "Bitte zuerst die Adresse des Endkunden ergänzen.");
        }
        // The price zone needs a clear country (snapshot-order-addresses D3/D6), shop customers included.
        if (!validCountry(kunde.address) || !validCountry(kunde.effectiveDeliveryAddress())) {
            throw new ApiException(409, "Bitte zuerst das Land des Endkunden ergänzen.");
        }
    }

    private static boolean validCountry(Address address) {
        return CustomerCountry.isValid(address.country);
    }
}
