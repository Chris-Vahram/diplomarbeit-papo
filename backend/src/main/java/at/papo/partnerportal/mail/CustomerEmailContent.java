package at.papo.partnerportal.mail;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.customer.Kunde;
import io.quarkus.mailer.Mail;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

// German plain-text DOI mails (customer-double-opt-in spec). The privacy information is a fixed
// short text; the confirmation page shows the company's full privacy policy (design, open
// question 2), so the mail links there.
final class CustomerEmailContent {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy")
            .withZone(ZoneId.of("Europe/Vienna"));

    private CustomerEmailContent() {
    }

    static Mail build(CustomerEmail email, String to, boolean redirected, String baseUrl) {
        Kunde kunde = email.kunde;
        String company = companyName(kunde.ownerPartner.company);
        String partner = kunde.ownerPartner.name;
        String name = customerName(kunde);
        String subject;
        StringBuilder body = new StringBuilder();
        if (redirected) {
            body.append("[Testumleitung – ursprünglich an: ")
                    .append(email.recipientRole == CustomerEmail.RecipientRole.CUSTOMER ? "Endkunde" : "Partner")
                    .append("]\n\n");
        }
        switch (email.type) {
            case DOI_REQUEST, DOI_REMINDER -> {
                boolean reminder = email.type == CustomerEmail.Type.DOI_REMINDER;
                String link = baseUrl + "/bestaetigen#" + email.linkToken;
                subject = (reminder ? "Erinnerung: " : "") + "Bitte bestätigen Sie Ihre Registrierung bei " + company;
                body.append("Guten Tag ").append(name).append(",\n\n")
                        .append(partner).append(" hat Ihre Registrierung bei ").append(company)
                        .append(" vorbereitet, um in Ihrem Namen Bestellungen vorzubereiten und durchzuführen.\n\n");
                if (reminder) {
                    body.append("Sie haben Ihre Registrierung noch nicht bestätigt. Ihre Adressdaten wurden deshalb "
                            + "bereits gelöscht; nach Ihrer Bestätigung erfasst ").append(partner)
                            .append(" sie neu.\n\n");
                }
                body.append("Bitte bestätigen Sie Ihre Registrierung bis ").append(date(email.linkExpiresAt))
                        .append(" über diesen Link:\n").append(link).append("\n\n")
                        .append("Datenschutzhinweis: ").append(company).append(" verarbeitet Ihren Namen, Ihre Adresse, ")
                        .append("Ihre E-Mail-Adresse und Ihre Telefonnummer, um Bestellungen abzuwickeln, die ")
                        .append(partner).append(" für Sie aufgibt. Die vollständige Datenschutzerklärung von ")
                        .append(company).append(" finden Sie hier:\n").append(link).append("\n\n")
                        .append("Wenn Sie diese Registrierung nicht veranlasst haben, müssen Sie nichts tun. "
                                + "Ohne Bestätigung werden Ihre Daten nach Ablauf der Frist gelöscht.\n");
            }
            case PARTNER_CUSTOMER_RECORDED -> {
                subject = "Endkunde " + name + " angelegt – Bestätigung ausstehend";
                body.append("Guten Tag,\n\nder Endkunde ").append(name).append(" wurde für ").append(partner)
                        .append(" erfasst. An die angegebene E-Mail-Adresse wurde ein Bestätigungslink gesendet.\n\n")
                        .append("Bestellungen für diesen Endkunden sind erst möglich, nachdem der Endkunde den Link in dieser "
                                + "E-Mail bestätigt hat. Der Link ist bis ").append(date(email.linkExpiresAt))
                        .append(" gültig.\n");
            }
            case PARTNER_CUSTOMER_CONFIRMED -> {
                subject = "Endkunde " + name + " hat bestätigt – bitte Daten neu erfassen";
                body.append("Guten Tag,\n\nder Endkunde ").append(name)
                        .append(" hat die Registrierung nach der Erinnerung bestätigt.\n\n")
                        .append("Adresse und Telefonnummer wurden nach Ablauf der Frist gelöscht. Bitte erfassen Sie "
                                + "die Daten unter „Meine Endkunden“ neu, bevor Sie eine Bestellung aufgeben.\n");
            }
            default -> throw new IllegalStateException("Unbekannter E-Mail-Typ");
        }
        body.append("\nFreundliche Grüße\n").append(company).append("\n");
        return Mail.withText(to, subject, body.toString());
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
