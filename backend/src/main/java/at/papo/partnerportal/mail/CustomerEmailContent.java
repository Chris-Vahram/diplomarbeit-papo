package at.papo.partnerportal.mail;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.doi.CustomerDoiService;
import io.quarkus.mailer.Mail;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

// German DOI mails (customer-double-opt-in spec), HTML with a confirmation button plus a plain-text
// alternative (MailLayout). The privacy information is a fixed short text; the confirmation page
// shows the company's full privacy policy (design, open question 2).
final class CustomerEmailContent {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy")
            .withZone(ZoneId.of("Europe/Vienna"));

    private CustomerEmailContent() {
    }

    static Mail build(CustomerEmail email, String to, boolean redirected, String baseUrl) {
        Kunde kunde = email.kunde;
        String company = companyName(kunde.ownerPartner.company);
        String partner = kunde.ownerPartner.displayName();
        String name = customerName(kunde);
        String subject;
        MailLayout mail = new MailLayout();
        if (redirected) {
            mail.banner("Testumleitung – ursprünglich an: "
                    + (email.recipientRole == CustomerEmail.RecipientRole.CUSTOMER ? "Endkunde" : "Partner"));
        }
        switch (email.type) {
            case DOI_REQUEST, DOI_REMINDER -> {
                boolean reminder = email.type == CustomerEmail.Type.DOI_REMINDER;
                String deadline = date(email.linkExpiresAt);
                subject = (reminder ? "Erinnerung: " : "") + "Bitte bestätigen Sie Ihre Registrierung bei " + company;
                mail.paragraph("Guten Tag " + name + ",")
                        .paragraph(partner + " hat Ihre Registrierung bei " + company
                                + " vorbereitet, um in Ihrem Namen Bestellungen vorzubereiten und durchzuführen.");
                if (reminder) {
                    mail.paragraph("Sie haben Ihre Registrierung noch nicht bestätigt. Ihre Adressdaten wurden deshalb "
                            + "bereits gelöscht; nach Ihrer Bestätigung erfasst " + partner + " sie neu.");
                }
                String link = baseUrl + "/bestaetigen#" + email.linkToken;
                mail.paragraph("Bitte bestätigen Sie Ihre Registrierung:")
                        .button("Registrierung bestätigen", link, "Der Link ist bis " + deadline + " gültig.")
                        .note("Datenschutzhinweis", company + " verarbeitet Ihren Namen, Ihre Adresse, Ihre "
                                + "E-Mail-Adresse und Ihre Telefonnummer, um Bestellungen abzuwickeln, die " + partner
                                + " für Sie aufgibt. Die vollständige Datenschutzerklärung von " + company
                                + " finden Sie auf der Bestätigungsseite.", "Datenschutzerklärung ansehen", link)
                        .note("Nicht von Ihnen veranlasst?", "Dann müssen Sie nichts tun. " + deletionText(email, deadline));
            }
            case PARTNER_CUSTOMER_RECORDED -> {
                subject = "Endkunde " + name + " angelegt – Bestätigung ausstehend";
                mail.paragraph("Guten Tag,")
                        .paragraph("der Endkunde " + name + " wurde für " + partner
                                + " erfasst. An die angegebene E-Mail-Adresse wurde ein Bestätigungslink gesendet.")
                        .paragraph("Bestellungen für diesen Endkunden sind erst möglich, nachdem der Endkunde den Link "
                                + "in dieser E-Mail bestätigt hat. Der Link ist bis " + date(email.linkExpiresAt)
                                + " gültig.");
            }
            case PARTNER_CUSTOMER_CONFIRMED -> {
                subject = "Endkunde " + name + " hat bestätigt – bitte Daten neu erfassen";
                mail.paragraph("Guten Tag,")
                        .paragraph("der Endkunde " + name + " hat die Registrierung nach der Erinnerung bestätigt.")
                        .paragraph("Adresse und Telefonnummer wurden nach Ablauf der Frist gelöscht. Bitte erfassen Sie "
                                + "die Daten unter „Meine Endkunden“ neu, bevor Sie eine Bestellung aufgeben.");
            }
            default -> throw new IllegalStateException("Unbekannter E-Mail-Typ");
        }
        return mail.build(to, subject, company);
    }

    // Deletion dates (CustomerDoiService): at the deadline address and phone go; name and e-mail stay
    // for the reminder window and, if the partner sends the reminder, until its link expires.
    private static String deletionText(CustomerEmail email, String deadline) {
        if (email.type == CustomerEmail.Type.DOI_REMINDER) {
            return "Ohne Bestätigung werden Ihr Name und Ihre E-Mail-Adresse am " + deadline
                    + " endgültig gelöscht.";
        }
        Instant latest = email.linkExpiresAt == null ? null
                : email.linkExpiresAt.plus(CustomerDoiService.REMINDER_WINDOW).plus(CustomerDoiService.REMINDER_VALIDITY);
        return "Ohne Bestätigung werden Ihre Adresse und Telefonnummer am " + deadline
                + " gelöscht, Ihr Name und Ihre E-Mail-Adresse spätestens am " + date(latest) + ".";
    }

    private static String date(Instant instant) {
        return instant == null ? "" : DATE.format(instant);
    }

    private static String customerName(Kunde kunde) {
        return (kunde.firstName != null && !kunde.firstName.isBlank() ? kunde.firstName + " " : "") + kunde.lastName;
    }

    private static String companyName(CompanyProfile profile) {
        return profile != null && profile.businessName != null ? profile.businessName : "PAPO Partnerportal";
    }
}
