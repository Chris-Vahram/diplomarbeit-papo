package at.papo.partnerportal.mail;

import io.quarkus.mailer.Mail;

import java.util.ArrayList;
import java.util.List;

// German review reminder for the company (shop-settings spec), without specification references.
final class ShopReviewReminderContent {

    private ShopReviewReminderContent() {
    }

    static Mail build(ShopReviewReminderEmail email, String to, boolean redirected, String baseUrl) {
        List<String> lines = new ArrayList<>();
        String stored = email.lines == null ? "" : email.lines;
        for (String row : stored.split("\n")) {
            if (row.isBlank()) {
                continue;
            }
            String[] parts = row.split("\t", -1);
            int days = parts.length > 2 ? Integer.parseInt(parts[2]) : 0;
            lines.add(parts[0] + " – " + (parts.length > 1 ? parts[1] : "Änderung") + " – wartet seit " + days + " "
                    + (days == 1 ? "Arbeitstag" : "Arbeitstagen"));
        }
        String sender = email.company.businessName != null ? email.company.businessName : "PAPO Partnerportal";
        MailLayout mail = new MailLayout();
        if (redirected) {
            mail.banner("Testumleitung – ursprünglich an: Erinnerungsadresse der Shop-Prüfungen");
        }
        String subject = lines.size() == 1 ? "Eine Shop-Prüfung wartet auf Ihre Entscheidung"
                : lines.size() + " Shop-Prüfungen warten auf Ihre Entscheidung";
        mail.paragraph("Guten Tag,")
                .paragraph(lines.size() == 1
                        ? "folgende Einreichung eines Partner-Webshops wartet auf Ihre Prüfung:"
                        : "folgende Einreichungen von Partner-Webshops warten auf Ihre Prüfung:")
                .lines(lines)
                .paragraph("Solange eine Einreichung offen ist, kann der Partner die Änderung nicht veröffentlichen.")
                .button("Shop-Prüfungen öffnen", baseUrl + "/#/company/shop-reviews", null)
                .note("Warum erhalte ich diese E-Mail?", "Ihre Adresse ist in den Shop-Einstellungen für "
                        + "Erinnerungen eingetragen. Dort können Sie die Erinnerungen ändern oder abschalten.");
        return mail.build(to, subject, sender);
    }
}
