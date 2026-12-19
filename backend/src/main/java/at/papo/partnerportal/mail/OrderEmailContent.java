package at.papo.partnerportal.mail;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.commission.CommissionMovement;
import at.papo.partnerportal.commission.CommissionRecord;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.customer.CustomerCountry;
import at.papo.partnerportal.doi.LegalVersions;
import at.papo.partnerportal.legal.OrderConfirmation;
import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.order.OrderOrigin;
import at.papo.partnerportal.order.OrderPurpose;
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
        String number = "Bestellung Nr. " + order.id + " vom " + order.orderDate.format(DATE);
        boolean own = order.purpose == OrderPurpose.OWN;
        switch (email.type) {
            case ORDER_CONFIRMATION -> {
                subject = "Ihre Bestellung Nr. " + order.id + " ist eingegangen";
                mail.title("Vielen Dank für Ihre Bestellung", number)
                        .paragraph("Guten Tag " + order.customerPersonName() + ",")
                        .paragraph(order.origin == OrderOrigin.SHOP
                                ? "Ihre Bestellung im Webshop von " + order.partner.displayName() + " ist bei "
                                        + sender + " eingegangen. Hier sehen Sie, was Sie bestellt haben."
                                : order.partner.displayName() + " hat in Ihrem Auftrag eine Bestellung bei " + sender
                                        + " aufgegeben. Hier sehen Sie, was für Sie bestellt wurde.")
                        .section("Bestellte Artikel")
                        .items(items(order, false));
                appendDelivery(mail, order);
                mail.section("Wie geht es weiter?")
                        .paragraph("Wir bearbeiten Ihre Bestellung und schicken Ihnen eine weitere E-Mail, "
                                + "sobald sie abgeschlossen ist.");
                appendLegalTexts(mail, order, baseUrl);
                appendContact(mail, order);
            }
            case SHIPPING_CONFIRMATION -> {
                subject = (own ? "Ihre Eigenbestellung Nr. " : "Ihre Bestellung Nr. ") + order.id + " wurde abgeschlossen";
                mail.title(own ? "Ihre Eigenbestellung ist abgeschlossen" : "Ihre Bestellung ist abgeschlossen", number)
                        .paragraph("Guten Tag " + order.customerPersonName() + ",")
                        .paragraph("Ihre " + (own ? "Eigenbestellung" : "Bestellung") + " bei " + sender
                                + " wurde abgeschlossen. Sie umfasst diese Artikel:")
                        .section("Bestellte Artikel")
                        .items(items(order, own));
                appendDelivery(mail, order);
                appendContact(mail, order);
            }
            case ORDER_NOTICE_PARTNER -> {
                if (own) {
                    subject = "Ihre Eigenbestellung Nr. " + order.id + " ist eingegangen";
                    mail.title("Eigenbestellung eingegangen", number)
                            .paragraph("Guten Tag,")
                            .paragraph("Ihre Eigenbestellung bei " + sender + " ist eingegangen. "
                                    + "Der Eigenrabatt ist in den Preisen bereits abgezogen.");
                    if (order.enteredByRole == at.papo.partnerportal.legal.OrderConfirmation.ActorRole.COMPANY) {
                        mail.paragraph("Die Firma hat diese Eigenbestellung in Ihrem Namen erfasst.");
                    }
                    appendBusiness(mail, order, false);
                    appendDelivery(mail, order);
                    break;
                }
                subject = "Neue Bestellung Nr. " + order.id + " für " + order.customerDisplayName();
                mail.title("Neue Bestellung für " + order.customerDisplayName(), number)
                        .paragraph("Guten Tag,")
                        .paragraph("für Ihre Partnerfirma " + order.partner.displayName()
                                + " wurde eine neue Bestellung erfasst.");
                appendConfirmation(mail, order);
                appendBusiness(mail, order, false);
            }
            case ORDER_NOTICE_COMPANY -> {
                String label = own ? "Neue Eigenbestellung" : "Neue Bestellung";
                subject = label + " Nr. " + order.id + " von " + order.partner.displayName();
                mail.title(label + " von " + order.partner.displayName(), number)
                        .paragraph("Guten Tag,")
                        .paragraph("im Partnerportal ist eine neue Bestellung eingegangen.");
                appendBusiness(mail, order, true);
            }
            default -> throw new IllegalStateException("Unbekannter E-Mail-Typ");
        }
        return mail.build(to, subject, sender);
    }

    private static void appendBusiness(MailLayout mail, Order order, boolean withPartner) {
        NumberFormat eur = NumberFormat.getCurrencyInstance(DE_AT);
        // Number and date are in the title; the partner notice names the end customer in the title too.
        if (withPartner) {
            mail.section("Übersicht").facts(List.of(
                    new String[] {"Partner", order.partner.displayName() + " (" + order.partner.partnerNumber + ")"},
                    order.purpose == OrderPurpose.OWN ? new String[] {"Art", "Eigenbestellung"}
                            : new String[] {"Endkunde", order.customerDisplayName()}));
        }
        mail.section("Artikel").items(items(order, true));
        List<String[]> totals = new ArrayList<>();
        totals.add(new String[] {"Bestellwert inkl. USt", eur.format(order.orderValue)});
        totals.add(new String[] {"Netto", eur.format(order.netValue)});
        CommissionRecord legacy = CommissionRecord.find("order", order).firstResult();
        if (legacy != null) {
            totals.add(new String[] {"Provision", eur.format(legacy.commissionValue) + " ("
                    + legacy.commissionPercentUsed.stripTrailingZeros().toPlainString() + " %)"});
        } else {
            BigDecimal provisional = CommissionMovement.getEntityManager().createQuery(
                    "select coalesce(sum(m.amount), 0) from CommissionMovement m where m.account = ?1 and m.order = ?2",
                    BigDecimal.class).setParameter(1, CommissionMovement.Account.PARTNER).setParameter(2, order)
                    .getSingleResult();
            totals.add(new String[] {"Provision (vorläufig)", eur.format(provisional)});
        }
        mail.totals(totals);
    }

    private static List<MailLayout.Item> items(Order order, boolean withPrices) {
        NumberFormat eur = NumberFormat.getCurrencyInstance(DE_AT);
        return order.items.stream().map(item -> withPrices
                ? new MailLayout.Item(item.quantity, item.product.name + discountLabel(item), eur.format(item.unitPriceSnapshot),
                        eur.format(item.unitPriceSnapshot.multiply(BigDecimal.valueOf(item.quantity))))
                : new MailLayout.Item(item.quantity, item.product.name, null, null)).toList();
    }

    // Own-order line with applied discount (partner-own-order D10); empty otherwise.
    private static String discountLabel(at.papo.partnerportal.order.OrderItem item) {
        if (item.ownDiscountPercent == null || item.ownDiscountPercent.signum() == 0) {
            return "";
        }
        NumberFormat percent = NumberFormat.getNumberInstance(DE_AT);
        percent.setMaximumFractionDigits(2);
        return " (" + percent.format(item.ownDiscountPercent) + " % Eigenrabatt)";
    }

    // Delivery address stored with the order at submission (snapshot-order-addresses D2).
    private static void appendDelivery(MailLayout mail, Order order) {
        Address a = order.shippingAddress;
        if (a == null) {
            return;
        }
        List<String> lines = new ArrayList<>();
        lines.add(order.customerDisplayName());
        if (order.customerContactLine() != null) {
            lines.add(order.customerContactLine());
        }
        lines.addAll(List.of(a.street, a.postalCode + " " + a.city, CustomerCountry.label(a.country)));
        mail.section("Lieferadresse").lines(lines);
    }

    // Links to the AGB and Widerrufsbelehrung versions stored on the order, never the current ones
    // (order-confirmation-with-legal-consent D4/D10). Orders from before the change have none.
    private static void appendLegalTexts(MailLayout mail, Order order, String baseUrl) {
        if (order.termsVersion == null || order.withdrawalVersion == null) {
            return;
        }
        boolean placeholder = LegalVersions.PLACEHOLDER.equals(order.termsVersion)
                || LegalVersions.PLACEHOLDER.equals(order.withdrawalVersion);
        mail.section("Rechtstexte zu Ihrer Bestellung")
                .paragraph("Für Ihre Bestellung gelten diese Fassungen:")
                .links(List.of(
                        new String[] {"AGB", baseUrl + "/rechtstexte/agb/" + order.termsVersion},
                        new String[] {"Widerrufsbelehrung", baseUrl + "/rechtstexte/widerruf/" + order.withdrawalVersion}));
        if (placeholder) {
            mail.warning(LegalVersions.PLACEHOLDER_NOTICE);
        }
    }

    // Who answers questions: the partner who placed the order, with e-mail and phone if known.
    private static void appendContact(MailLayout mail, Order order) {
        List<String> lines = new ArrayList<>();
        lines.add(order.partner.displayName());
        if (order.partner.email != null && !order.partner.email.isBlank()) {
            lines.add("E-Mail: " + order.partner.email);
        }
        if (order.partner.phone != null && !order.partner.phone.isBlank()) {
            lines.add("Telefon: " + order.partner.phone);
        }
        mail.section("Fragen zu Ihrer Bestellung")
                .paragraph("Bitte wenden Sie sich an:")
                .lines(lines);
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
