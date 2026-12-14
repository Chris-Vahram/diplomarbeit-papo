package at.papo.partnerportal.mail;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.commission.CommissionRecord;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.doi.LegalVersions;
import at.papo.partnerportal.legal.OrderConfirmation;
import at.papo.partnerportal.order.Order;
import io.quarkus.mailer.Mail;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// German order mails as HTML with a plain-text alternative (MailLayout, same look as the DOI mails).
// Customer mails carry no prices (net/gross for end customers is still an open company question,
// send-order-emails design "Content").
final class OrderEmailContent {

    private static final Locale DE_AT = Locale.forLanguageTag("de-AT");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final ZoneId VIENNA = ZoneId.of("Europe/Vienna");

    private OrderEmailContent() {
    }

    static Mail build(OrderEmail email, String to, boolean redirected, String baseUrl) {
        Order order = email.order;
        String sender = senderName(order.partner.company);
        String subject;
        MailLayout mail = new MailLayout();
        if (redirected) {
            mail.banner("Testumleitung – ursprünglich an: " + roleLabel(email.recipientRole));
        }
        switch (email.type) {
            case ORDER_CONFIRMATION -> {
                subject = "Ihre Bestellung Nr. " + order.id + " ist eingegangen";
                mail.paragraph("Guten Tag " + customerName(order.kunde) + ",")
                        .paragraph("vielen Dank für Ihre Bestellung bei " + order.partner.displayName()
                                + ". Folgende Artikel haben wir erhalten:")
                        .items(items(order, false));
                appendDelivery(mail, order);
                appendLegalTexts(mail, order, baseUrl);
                mail.paragraph("Bei Fragen wenden Sie sich bitte an " + order.partner.displayName() + ".");
            }
            case SHIPPING_CONFIRMATION -> {
                subject = "Ihre Bestellung Nr. " + order.id + " wurde abgeschlossen";
                mail.paragraph("Guten Tag " + customerName(order.kunde) + ",")
                        .paragraph("Ihre Bestellung Nr. " + order.id + " vom " + order.orderDate.format(DATE)
                                + " wurde abgeschlossen:")
                        .items(items(order, false));
                appendDelivery(mail, order);
                mail.paragraph("Bei Fragen wenden Sie sich bitte an " + order.partner.displayName() + ".");
            }
            case ORDER_NOTICE_PARTNER -> {
                subject = "Neue Bestellung Nr. " + order.id + " für " + customerName(order.kunde);
                mail.paragraph("Guten Tag,")
                        .paragraph("für Ihre Partnerfirma " + order.partner.displayName()
                                + " wurde eine neue Bestellung erfasst.");
                appendConfirmation(mail, order);
                appendBusiness(mail, order, false);
            }
            case ORDER_NOTICE_COMPANY -> {
                subject = "Neue Bestellung Nr. " + order.id + " von " + order.partner.displayName();
                mail.paragraph("Guten Tag,")
                        .paragraph("im Partnerportal ist eine neue Bestellung eingegangen.");
                appendBusiness(mail, order, true);
            }
            default -> throw new IllegalStateException("Unbekannter E-Mail-Typ");
        }
        return mail.build(to, subject, sender);
    }

    private static void appendBusiness(MailLayout mail, Order order, boolean withPartner) {
        NumberFormat eur = NumberFormat.getCurrencyInstance(DE_AT);
        List<String[]> facts = new ArrayList<>();
        if (withPartner) {
            facts.add(new String[] {"Partner", order.partner.displayName() + " (" + order.partner.partnerNumber + ")"});
        }
        facts.add(new String[] {"Bestellnummer", String.valueOf(order.id)});
        facts.add(new String[] {"Datum", order.orderDate.format(DATE)});
        facts.add(new String[] {"Endkunde", customerName(order.kunde)});
        mail.facts(facts).items(items(order, true));
        List<String[]> totals = new ArrayList<>();
        totals.add(new String[] {"Bestellwert", eur.format(order.orderValue) + " inkl. USt (netto "
                + eur.format(order.netValue) + ")"});
        CommissionRecord commission = CommissionRecord.find("order", order).firstResult();
        if (commission != null) {
            totals.add(new String[] {"Provision", eur.format(commission.commissionValue) + " ("
                    + commission.commissionPercentUsed.stripTrailingZeros().toPlainString() + " %)"});
        }
        mail.facts(totals);
    }

    private static List<MailLayout.Item> items(Order order, boolean withPrices) {
        NumberFormat eur = NumberFormat.getCurrencyInstance(DE_AT);
        return order.items.stream().map(item -> withPrices
                ? new MailLayout.Item(item.quantity, item.product.name, eur.format(item.unitPriceSnapshot),
                        eur.format(item.unitPriceSnapshot.multiply(BigDecimal.valueOf(item.quantity))))
                : new MailLayout.Item(item.quantity, item.product.name, null, null)).toList();
    }

    private static void appendDelivery(MailLayout mail, Order order) {
        Address a = order.kunde.address;
        if (a == null) {
            return;
        }
        mail.lines("Lieferadresse", List.of(customerName(order.kunde), a.street, a.postalCode + " " + a.city, a.country));
    }

    // Links to the AGB and Widerrufsbelehrung versions stored on the order, never the current ones
    // (order-confirmation-with-legal-consent D4/D10). Orders from before the change have none.
    private static void appendLegalTexts(MailLayout mail, Order order, String baseUrl) {
        if (order.termsVersion == null || order.withdrawalVersion == null) {
            return;
        }
        boolean placeholder = LegalVersions.PLACEHOLDER.equals(order.termsVersion)
                || LegalVersions.PLACEHOLDER.equals(order.withdrawalVersion);
        mail.links("Rechtstexte zu Ihrer Bestellung", List.of(
                        new String[] {"AGB", baseUrl + "/rechtstexte/agb/" + order.termsVersion},
                        new String[] {"Widerrufsbelehrung", baseUrl + "/rechtstexte/widerruf/" + order.withdrawalVersion}),
                placeholder ? LegalVersions.PLACEHOLDER_NOTICE : null);
    }

    // When the legal confirmation of a portal order was recorded (D10); shop orders have none.
    private static void appendConfirmation(MailLayout mail, Order order) {
        OrderConfirmation record = OrderConfirmation.find("orderId", order.id).firstResult();
        if (record == null) {
            return;
        }
        var at = record.confirmedAt.atZone(VIENNA);
        String when = at.format(DATE) + " um " + at.format(TIME);
        if (record.actorRole == OrderConfirmation.ActorRole.COMPANY) {
            mail.paragraph("Die Bestellung wurde von " + senderName(order.partner.company)
                    + " in Ihrem Namen erfasst und am " + when + " bestätigt.");
        } else {
            mail.paragraph("Sie haben am " + when + " bestätigt, dass Sie im Auftrag des Endkunden bestellen "
                    + "und dieser über Widerrufsbelehrung und AGB informiert wurde.");
        }
    }

    private static String customerName(Kunde kunde) {
        return (kunde.firstName != null && !kunde.firstName.isBlank() ? kunde.firstName + " " : "") + kunde.lastName;
    }

    // Signed by the order's own company (add-company-tenancy D6), never by a singleton profile.
    private static String senderName(CompanyProfile profile) {
        return profile != null && profile.businessName != null ? profile.businessName : "PAPO Partnerportal";
    }

    private static String roleLabel(OrderEmail.RecipientRole role) {
        return switch (role) {
            case CUSTOMER -> "Endkunde";
            case PARTNER -> "Partner";
            case COMPANY -> "Firma";
        };
    }
}
