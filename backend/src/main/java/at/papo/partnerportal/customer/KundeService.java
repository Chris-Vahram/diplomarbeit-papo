package at.papo.partnerportal.customer;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.common.AddressRequest;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.doi.CustomerAuthorization;
import at.papo.partnerportal.doi.CustomerDoiService;
import at.papo.partnerportal.legal.OrderConfirmation;
import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.partner.Salutation;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.regex.Pattern;

// Kunde records are scoped per creating partner (design.md, "Kunde scoping").
@ApplicationScoped
public class KundeService {

    @Inject
    CustomerDoiService doiService;

    // Digits, spaces and + / - ( ), at most 30 characters; at least six digits are checked separately.
    private static final Pattern PHONE = Pattern.compile("^[0-9 +/()\\-]{1,30}$");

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
        validatePortal(request);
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
        kunde.createdAt = Instant.now();
        applyMasterData(kunde, request);
        kunde.persist();
        return kunde;
    }

    // Edits the customer record; orders keep the customer data stored at submission.
    @Transactional
    public KundeDto update(Partner partner, Long id, KundeRequest request, String loginSubject) {
        Kunde kunde = findOwnedOrThrow(partner, id);
        rejectOwnCustomer(kunde, OwnCustomerService.PARTNER_EDIT_REJECTED);
        applyUpdate(kunde, request, OrderConfirmation.ActorRole.PARTNER, loginSubject);
        return KundeDto.from(kunde, lastOrderDate(kunde));
    }

    // Company correction (company-endcustomer-overview D1/D5): same rules as the partner edit,
    // shop customers stay read-only. The owner never changes: KundeRequest has no partner field.
    @Transactional
    public CompanyKundeDetailDto updateForCompany(CompanyProfile company, Long id, KundeRequest request,
                                                  String loginSubject) {
        Kunde kunde = findForCompanyOrThrow(company, id);
        rejectOwnCustomer(kunde, OwnCustomerService.COMPANY_EDIT_REJECTED);
        if (kunde.origin == KundeOrigin.SHOP) {
            throw new ApiException(409, "Shop-Endkunden pflegen ihre Daten selbst.");
        }
        applyUpdate(kunde, request, OrderConfirmation.ActorRole.COMPANY, loginSubject);
        return detail(kunde);
    }

    // Shared edit of partner and company: validation, master data, DOI restart on a new e-mail
    // and the last-change marker (D4).
    private void applyUpdate(Kunde kunde, KundeRequest request, OrderConfirmation.ActorRole role, String loginSubject) {
        if (kunde.doiStatus == DoiStatus.ABGELAUFEN) {
            throw new ApiException(409, "Abgelaufene Endkunden können nicht bearbeitet werden.");
        }
        if (kunde.origin != KundeOrigin.SHOP) {
            validatePortal(request);
        }
        boolean emailChanged = !normalizedEmail(kunde.email).equals(normalizedEmail(request.email()));
        kunde.lastName = request.lastName();
        kunde.address = request.address().toEntity();
        kunde.firstName = request.firstName();
        kunde.email = request.email();
        kunde.phone = request.phone();
        applyMasterData(kunde, request);
        // The consent belongs to the address: a new address restarts the DOI (design D7).
        if (emailChanged && kunde.origin != KundeOrigin.SHOP) {
            doiService.restart(kunde);
        }
        kunde.lastChangedAt = Instant.now();
        kunde.lastChangedByRole = role;
        kunde.lastChangedBySubject = loginSubject;
    }

    private static LocalDate lastOrderDate(Kunde kunde) {
        return Kunde.getEntityManager()
                .createQuery("select max(o.orderDate) from Order o where o.kunde = :kunde", LocalDate.class)
                .setParameter("kunde", kunde)
                .getSingleResult();
    }

    // --- Company view (company-endcustomer-overview) ---

    // One query with the owning partner fetched (D2); customers of inactive partners included.
    public List<CompanyKundeDto> listForCompany(CompanyProfile company) {
        List<Object[]> rows = Kunde.getEntityManager()
                .createQuery("""
                        select k, max(o.orderDate)
                        from Kunde k join fetch k.ownerPartner p left join Order o on o.kunde = k
                        where p.company = :company
                        group by k, p
                        """, Object[].class)
                .setParameter("company", company)
                .getResultList();
        return rows.stream()
                .map(row -> CompanyKundeDto.from((Kunde) row[0], (LocalDate) row[1]))
                .toList();
    }

    public CompanyKundeDetailDto detailForCompany(CompanyProfile company, Long id) {
        return detail(findForCompanyOrThrow(company, id));
    }

    private static CompanyKundeDetailDto detail(Kunde kunde) {
        CustomerAuthorization authorization = CustomerAuthorization
                .<CustomerAuthorization>find("kundeId = ?1 order by id", kunde.id).firstResult();
        List<Order> orders = Order.<Order>find("kunde = ?1 order by orderDate desc, id desc", kunde).list();
        return CompanyKundeDetailDto.from(kunde, authorization, orders);
    }

    // A customer of another company looks like a missing one (D2).
    public Kunde findForCompanyOrThrow(CompanyProfile company, Long id) {
        Kunde kunde = Kunde.find("id = ?1 and ownerPartner.company = ?2", id, company).firstResult();
        if (kunde == null) {
            throw new ApiException(404, "Kunde nicht gefunden.");
        }
        return kunde;
    }

    @Transactional
    public KundeDto sendReminder(Partner partner, Long id) {
        Kunde kunde = findOwnedOrThrow(partner, id);
        rejectOwnCustomer(kunde, OwnCustomerService.PARTNER_EDIT_REJECTED);
        doiService.sendReminder(kunde);
        return KundeDto.from(kunde);
    }

    // Only end customers without orders: orders and commission records keep their customer.
    @Transactional
    public void delete(Partner partner, Long id) {
        Kunde kunde = findOwnedOrThrow(partner, id);
        rejectOwnCustomer(kunde, OwnCustomerService.PARTNER_EDIT_REJECTED);
        if (Order.count("kunde", kunde) > 0) {
            throw new ApiException(409, "Endkunden mit Bestellungen können nicht gelöscht werden.");
        }
        doiService.deleteManually(kunde);
    }

    // The own customer "Eigenbedarf" is mirrored from the partner data (partner-own-order D2).
    private static void rejectOwnCustomer(Kunde kunde, String message) {
        if (kunde.origin == KundeOrigin.SELF) {
            throw new ApiException(409, message);
        }
    }

    // Fields of add-customer-master-data; a private customer keeps no company name (design D3).
    private static void applyMasterData(Kunde kunde, KundeRequest request) {
        kunde.customerType = request.customerType() == null ? CustomerType.PRIVAT : request.customerType();
        kunde.companyName = kunde.customerType == CustomerType.FIRMA ? strip(request.companyName()) : null;
        kunde.salutation = Salutation.parse(request.salutation());
        kunde.language = request.language();
        kunde.deliveryAddress = request.deliveryAddress() == null ? null : request.deliveryAddress().toEntity();
    }

    // Portal-only required fields (customer-management "Mandatory customer fields"); the shop
    // checkout keeps its own validation.
    static void validatePortal(KundeRequest request) {
        if (request.customerType() == null) {
            throw new ApiException(400, "Kundentyp ist erforderlich.");
        }
        if (request.customerType() == CustomerType.FIRMA && isBlank(request.companyName())) {
            throw new ApiException(400, "Firmenname ist erforderlich.");
        }
        if (Salutation.parse(request.salutation()) == null) {
            throw new ApiException(400, "Anrede ist erforderlich.");
        }
        if (isBlank(request.firstName())) {
            throw new ApiException(400, "Vorname ist erforderlich.");
        }
        if (isBlank(request.phone())) {
            throw new ApiException(400, "Telefonnummer ist erforderlich.");
        }
        String phone = request.phone().strip();
        if (!PHONE.matcher(phone).matches() || phone.chars().filter(Character::isDigit).count() < 6) {
            throw new ApiException(400, "Telefonnummer ist ungültig.");
        }
        if (request.language() == null) {
            throw new ApiException(400, "Sprache ist erforderlich.");
        }
        requireCountry(request.address().country());
        AddressRequest delivery = request.deliveryAddress();
        if (delivery != null) {
            if (isBlank(delivery.street())) {
                throw new ApiException(400, "Lieferadresse: Straße und Hausnummer ist erforderlich.");
            }
            if (delivery.street().strip().length() > 255) {
                throw new ApiException(400, "Lieferadresse: Straße und Hausnummer darf höchstens 255 Zeichen lang sein.");
            }
            if (isBlank(delivery.postalCode())) {
                throw new ApiException(400, "Lieferadresse: Postleitzahl ist erforderlich.");
            }
            if (isBlank(delivery.city())) {
                throw new ApiException(400, "Lieferadresse: Ort ist erforderlich.");
            }
            requireCountry(delivery.country());
        }
    }

    private static void requireCountry(String country) {
        if (!CustomerCountry.isValid(country)) {
            throw new ApiException(400, "Bitte Österreich oder Deutschland wählen.");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String strip(String value) {
        return value == null ? null : value.strip();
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
