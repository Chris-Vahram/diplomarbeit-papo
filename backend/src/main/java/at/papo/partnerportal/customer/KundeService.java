package at.papo.partnerportal.customer;

import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.doi.CustomerDoiService;
import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.partner.Partner;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.LocalDate;
import java.util.List;

// Kunde records are scoped per creating partner (design.md, "Kunde scoping").
@ApplicationScoped
public class KundeService {

    @Inject
    CustomerDoiService doiService;

    // Single grouped left-join query — no per-Kunde order lookups (design.md, decision 2).
    private static final String LIST_WITH_LAST_ORDER_DATE = """
            select k, max(o.orderDate)
            from Kunde k left join Order o on o.kunde = k
            where k.ownerPartner = :partner
            group by k
            """;

    public List<KundeDto> listForPartner(Partner partner) {
        List<Object[]> rows = Kunde.getEntityManager()
                .createQuery(LIST_WITH_LAST_ORDER_DATE, Object[].class)
                .setParameter("partner", partner)
                .getResultList();
        return rows.stream()
                .map(row -> KundeDto.from((Kunde) row[0], (LocalDate) row[1]))
                .toList();
    }

    // Portal creation (customer-double-opt-in spec): the four checkboxes are checked before
    // anything is saved; the customer starts in DOI_OFFEN with authorization record and mails.
    @Transactional
    public KundeDto create(Partner partner, KundeRequest request, String loginSubject) {
        CustomerDoiService.requireAuthorization(request.authorization());
        Kunde kunde = createEntity(partner, request, KundeOrigin.PORTAL);
        doiService.startForNewCustomer(kunde, loginSubject);
        return KundeDto.from(kunde);
    }

    // Shop orders always create a new record (customer-management "Customer origin"): no
    // matching against existing customers, so a visitor can never change partner data.
    // Shop customers have no DOI status.
    @Transactional
    public Kunde createEntity(Partner partner, KundeRequest request, KundeOrigin origin) {
        Kunde kunde = new Kunde();
        kunde.ownerPartner = partner;
        kunde.origin = origin;
        kunde.lastName = request.lastName();
        kunde.address = request.address().toEntity();
        kunde.firstName = request.firstName();
        kunde.email = request.email();
        kunde.phone = request.phone();
        kunde.persist();
        return kunde;
    }

    // Edits the shared record in place, so existing orders show the new data too
    // (no snapshot - edit-partner-end-customers design).
    @Transactional
    public KundeDto update(Partner partner, Long id, KundeRequest request) {
        Kunde kunde = findOwnedOrThrow(partner, id);
        if (kunde.doiStatus == DoiStatus.ABGELAUFEN) {
            throw new ApiException(409, "Abgelaufene Endkunden können nicht bearbeitet werden.");
        }
        boolean emailChanged = !normalizedEmail(kunde.email).equals(normalizedEmail(request.email()));
        kunde.lastName = request.lastName();
        kunde.address = request.address().toEntity();
        kunde.firstName = request.firstName();
        kunde.email = request.email();
        kunde.phone = request.phone();
        // The consent belongs to the address: a new address restarts the DOI (design D7).
        if (emailChanged && kunde.origin != KundeOrigin.SHOP) {
            doiService.restart(kunde);
        }
        LocalDate lastOrderDate = Kunde.getEntityManager()
                .createQuery("select max(o.orderDate) from Order o where o.kunde = :kunde", LocalDate.class)
                .setParameter("kunde", kunde)
                .getSingleResult();
        return KundeDto.from(kunde, lastOrderDate);
    }

    @Transactional
    public KundeDto sendReminder(Partner partner, Long id) {
        Kunde kunde = findOwnedOrThrow(partner, id);
        doiService.sendReminder(kunde);
        return KundeDto.from(kunde);
    }

    // Only end customers without orders: orders and commission records keep their customer.
    @Transactional
    public void delete(Partner partner, Long id) {
        Kunde kunde = findOwnedOrThrow(partner, id);
        if (Order.count("kunde", kunde) > 0) {
            throw new ApiException(409, "Endkunden mit Bestellungen können nicht gelöscht werden.");
        }
        doiService.deleteManually(kunde);
    }

    private static String normalizedEmail(String email) {
        return email == null ? "" : email.strip().toLowerCase(java.util.Locale.ROOT);
    }

    public Kunde findOwnedOrThrow(Partner partner, Long id) {
        Kunde kunde = Kunde.find("id = ?1 and ownerPartner = ?2", id, partner).firstResult();
        if (kunde == null) {
            throw new ApiException(404, "Kunde nicht gefunden.");
        }
        return kunde;
    }
}
