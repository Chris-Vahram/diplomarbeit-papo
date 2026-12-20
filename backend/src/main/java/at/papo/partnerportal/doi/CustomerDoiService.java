package at.papo.partnerportal.doi;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.customer.CustomerAuthorizationRequest;
import at.papo.partnerportal.customer.DoiStatus;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.customer.KundeOrigin;
import at.papo.partnerportal.mail.CustomerEmail;
import at.papo.partnerportal.legal.LegalTextArchive;
import at.papo.partnerportal.mail.CustomerEmailService;
import io.quarkus.logging.Log;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

// DOI lifecycle of portal end customers (customer-double-opt-in spec, design D1-D7):
// OFFEN -> BESTAETIGT, or after 14 days ABGELAUFEN (partial deletion), one reminder, then
// final deletion. Methods without @Transactional run inside the caller's transaction.
@ApplicationScoped
public class CustomerDoiService {

    static final Duration INITIAL_VALIDITY = Duration.ofDays(14);
    public static final Duration REMINDER_VALIDITY = Duration.ofDays(7);
    // Time after the expiry in which the partner may still send the reminder.
    public static final Duration REMINDER_WINDOW = Duration.ofDays(7);

    static final String INVALID_LINK = "Dieser Link ist ungültig oder abgelaufen.";

    @Inject
    DoiClock clock;

    @Inject
    CustomerEmailService customerEmailService;

    @Inject
    LegalTextArchive legalTextArchive;

    public static void requireAuthorization(CustomerAuthorizationRequest authorization) {
        if (authorization == null || !authorization.allConfirmed()) {
            throw new ApiException(400, "Bitte alle vier Bestätigungen ankreuzen.");
        }
    }

    // A newly created portal customer: authorization record, then the first DOI link.
    public void startForNewCustomer(Kunde kunde, String loginSubject) {
        CompanyProfile company = kunde.ownerPartner.company;
        CustomerAuthorization record = new CustomerAuthorization();
        record.kundeId = kunde.id;
        record.partnerId = kunde.ownerPartner.id;
        record.companyId = company == null ? null : company.id;
        record.loginSubject = loginSubject;
        record.processId = UUID.randomUUID();
        record.confirmedAt = clock.now();
        record.authorizationTextVersion = LegalVersions.AUTHORIZATION_TEXT_VERSION;
        record.privacyVersion = LegalVersions.of(company == null ? null : company.legalDatenschutz);
        record.withdrawalVersion = LegalVersions.of(company == null ? null : company.legalWiderruf);
        record.termsVersion = LegalVersions.of(company == null ? null : company.legalAgb);
        record.persist();
        legalTextArchive.storeCurrent(company);
        restart(kunde);
    }

    // New customer or changed e-mail address: OFFEN with a new 14-day link (design D7).
    public void restart(Kunde kunde) {
        if (kunde.origin == KundeOrigin.SELF) {
            return;
        }
        Instant now = clock.now();
        kunde.doiStatus = DoiStatus.OFFEN;
        kunde.doiDeadline = now.plus(INITIAL_VALIDITY);
        kunde.doiConfirmedAt = null;
        kunde.doiExpiredAt = null;
        kunde.doiReminderSentAt = null;
        kunde.doiLegacy = false;
        String token = issueToken(kunde, CustomerDoiToken.Kind.INITIAL, kunde.doiDeadline);
        customerEmailService.queue(kunde, CustomerEmail.Type.DOI_REQUEST, token, kunde.doiDeadline);
        customerEmailService.queue(kunde, CustomerEmail.Type.PARTNER_CUSTOMER_RECORDED, null, kunde.doiDeadline);
    }

    // Exactly one reminder, only while the customer is expired (customer-double-opt-in spec).
    public void sendReminder(Kunde kunde) {
        if (kunde.origin == KundeOrigin.SELF || kunde.doiStatus != DoiStatus.ABGELAUFEN || kunde.doiReminderSentAt != null) {
            throw new ApiException(409, "Ein Reminder ist für diesen Endkunden nicht möglich.");
        }
        Instant now = clock.now();
        kunde.doiReminderSentAt = now;
        kunde.doiDeadline = now.plus(REMINDER_VALIDITY);
        String token = issueToken(kunde, CustomerDoiToken.Kind.REMINDER, kunde.doiDeadline);
        customerEmailService.queue(kunde, CustomerEmail.Type.DOI_REMINDER, token, kunde.doiDeadline);
    }

    public DoiPreviewDto preview(String token) {
        Kunde kunde = validToken(token).kunde;
        CompanyProfile company = kunde.ownerPartner.company;
        String privacy = company == null || company.legalDatenschutz == null || company.legalDatenschutz.isBlank()
                ? null : company.legalDatenschutz;
        return new DoiPreviewDto(company == null ? "PAPO Partnerportal" : company.businessName,
                kunde.ownerPartner.displayName(), privacy);
    }

    @Transactional
    public void confirm(String token) {
        CustomerDoiToken doiToken = validToken(token);
        Instant now = clock.now();
        // Conditional update: of two concurrent clicks only one confirms.
        if (CustomerDoiToken.update("usedAt = ?1 where id = ?2 and usedAt is null", now, doiToken.id) != 1) {
            throw new ApiException(404, INVALID_LINK);
        }
        Kunde kunde = doiToken.kunde;
        kunde.doiStatus = DoiStatus.BESTAETIGT;
        kunde.doiConfirmedAt = now;
        kunde.doiDeadline = null;
        if (doiToken.kind == CustomerDoiToken.Kind.REMINDER) {
            customerEmailService.queue(kunde, CustomerEmail.Type.PARTNER_CUSTOMER_CONFIRMED, null, null);
        }
    }

    // Unknown, used and expired tokens look the same (design D3).
    private CustomerDoiToken validToken(String token) {
        if (token == null || token.isBlank() || token.length() > 128) {
            throw new ApiException(404, INVALID_LINK);
        }
        CustomerDoiToken doiToken = CustomerDoiToken.find("tokenHash", DoiTokens.hash(token.strip())).firstResult();
        if (doiToken == null || doiToken.usedAt != null || !doiToken.expiresAt.isAfter(clock.now())
                || doiToken.kunde.doiStatus == DoiStatus.BESTAETIGT) {
            throw new ApiException(404, INVALID_LINK);
        }
        return doiToken;
    }

    // A new link invalidates every open link of the customer and its unsent mails.
    private String issueToken(Kunde kunde, CustomerDoiToken.Kind kind, Instant expiresAt) {
        Instant now = clock.now();
        CustomerDoiToken.update("usedAt = ?1 where kunde = ?2 and usedAt is null", now, kunde);
        customerEmailService.supersedeLinks(kunde);
        String token = DoiTokens.generate();
        CustomerDoiToken doiToken = new CustomerDoiToken();
        doiToken.kunde = kunde;
        doiToken.tokenHash = DoiTokens.hash(token);
        doiToken.kind = kind;
        doiToken.expiresAt = expiresAt;
        doiToken.createdAt = now;
        doiToken.persist();
        return token;
    }

    // --- Scheduled steps (CustomerDoiJob), one customer per transaction ---

    public List<Long> dueForExpiry() {
        // The own customer "Eigenbedarf" never has a DOI (partner-own-order); filtered explicitly.
        return Kunde.<Kunde>find("doiStatus = ?1 and doiDeadline < ?2 and origin <> ?3", DoiStatus.OFFEN, clock.now(),
                        KundeOrigin.SELF)
                .stream().map(k -> k.id).toList();
    }

    public List<Long> dueForDeletion() {
        Instant now = clock.now();
        return Kunde.<Kunde>find("doiStatus = ?1 and origin <> ?4 and ((doiReminderSentAt is not null and doiDeadline < ?2) "
                        + "or (doiReminderSentAt is null and doiExpiredAt < ?3))",
                DoiStatus.ABGELAUFEN, now, now.minus(REMINDER_WINDOW), KundeOrigin.SELF).stream().map(k -> k.id).toList();
    }

    // OFFEN past its deadline -> ABGELAUFEN: only customer type, company name, first name, last name
    // and e-mail stay (customer-double-opt-in "Expiry with partial deletion").
    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public void expire(Long kundeId) {
        Instant now = clock.now();
        Kunde kunde = Kunde.findById(kundeId);
        if (kunde == null || kunde.doiStatus != DoiStatus.OFFEN || !kunde.doiDeadline.isBefore(now)) {
            return;
        }
        kunde.doiStatus = DoiStatus.ABGELAUFEN;
        kunde.doiExpiredAt = now;
        kunde.address = null;
        kunde.deliveryAddress = null;
        kunde.phone = null;
        kunde.salutation = null;
        kunde.language = null;
        CustomerDoiToken.update("usedAt = ?1 where kunde = ?2 and usedAt is null", now, kunde);
        customerEmailService.supersedeLinks(kunde);
        log(kunde, CustomerDeletionLog.Step.PARTIAL, DoiStatus.OFFEN, now);
    }

    // Reminder unanswered or never sent: the customer, its links and its mails are removed.
    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public void delete(Long kundeId) {
        Kunde kunde = Kunde.findById(kundeId);
        if (kunde == null || kunde.doiStatus != DoiStatus.ABGELAUFEN) {
            return;
        }
        Instant now = clock.now();
        log(kunde, CustomerDeletionLog.Step.FINAL, DoiStatus.ABGELAUFEN, now);
        CustomerDoiToken.delete("kunde", kunde);
        customerEmailService.deleteFor(kunde);
        kunde.delete();
    }

    // Manual deletion by the partner (customer-management spec); the caller has checked ownership
    // and that the customer has no orders. The authorization record stays as proof.
    public void deleteManually(Kunde kunde) {
        log(kunde, CustomerDeletionLog.Step.MANUAL, kunde.doiStatus, clock.now());
        CustomerDoiToken.delete("kunde", kunde);
        customerEmailService.deleteFor(kunde);
        kunde.delete();
    }

    private void log(Kunde kunde, CustomerDeletionLog.Step step, DoiStatus previous, Instant now) {
        CustomerDeletionLog entry = new CustomerDeletionLog();
        entry.kundeId = kunde.id;
        entry.partnerId = kunde.ownerPartner.id;
        entry.companyId = kunde.ownerPartner.company == null ? null : kunde.ownerPartner.company.id;
        entry.step = step;
        entry.previousStatus = previous;
        entry.deletedAt = now;
        entry.persist();
        Log.infof("Endkunde %d: DOI %s", kunde.id, step);
    }
}
