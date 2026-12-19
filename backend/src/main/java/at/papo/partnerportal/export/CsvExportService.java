package at.papo.partnerportal.export;

import at.papo.partnerportal.commission.CommissionMovement;
import at.papo.partnerportal.commission.CommissionRecord;
import at.papo.partnerportal.commission.CommissionService;
import at.papo.partnerportal.commission.OrderCommission;
import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.order.OrderDto;
import at.papo.partnerportal.order.OrderPurpose;
import at.papo.partnerportal.order.OrderStatus;
import at.papo.partnerportal.security.CurrentCompany;
import com.opencsv.CSVWriter;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

// German-locale Excel (Austrian client) expects ';' as separator and a UTF-8 BOM
// to render ä/ö/ü/ß correctly instead of mojibake - mirrors the encoding rules
// the CSV importer already applies for the opposite direction (data-export spec).
@ApplicationScoped
public class CsvExportService {

    private static final byte[] UTF8_BOM = { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF };

    private static final Map<OrderStatus, String> STATUS_LABELS = Map.of(
            OrderStatus.SUBMITTED, "Eingereicht",
            OrderStatus.REVIEWED, "Geprüft",
            OrderStatus.FULFILLED, "Abgeschlossen"
    );

    private static final DateTimeFormatter GERMAN_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    @Inject
    CurrentCompany currentCompany;

    @Inject
    CommissionService commissionService;

    public byte[] exportOrders() {
        List<Order> orders = Order.list("partner.company = ?1 order by id", currentCompany.resolve());
        Map<Long, OrderCommission> commissionsByOrderId = commissionService.forOrders(orders);

        return writeCsv(new String[] { "Datum", "Partner", "Kunde", "Wert brutto", "Netto", "USt", "Provision %",
                        "Provision", "Provisionsstatus", "Status", "Art", "Eigenrabatt" },
                orders, order -> {
                    OrderCommission commission = commissionsByOrderId.get(order.id);
                    return new String[] {
                            formatDate(order.orderDate),
                            sanitizeFormula(order.partner.displayName()),
                            sanitizeFormula(order.customerDisplayName()),
                            formatMoney(order.orderValue),
                            formatMoney(order.netValue),
                            formatMoney(order.taxValue),
                            // Percentage only for legacy orders (data-export spec); movements mix rates.
                            commission != null && commission.percentUsed() != null
                                    ? formatMoney(commission.percentUsed()) : "",
                            commission != null ? formatMoney(commission.value()) : "",
                            // Movement-based values stay provisional until settlement (commission-ledger spec).
                            commission != null && commission.provisional() ? "vorläufig" : "",
                            STATUS_LABELS.get(order.status),
                            // partner-own-order: purpose and discount amount of own orders.
                            order.purpose == OrderPurpose.OWN ? "Eigenbestellung" : "Kundenbestellung",
                            order.purpose == OrderPurpose.OWN ? formatMoney(OrderDto.ownDiscountValue(order)) : "",
                    };
                });
    }

    // One row per partner movement and one per legacy record (data-export spec); pool bookings are
    // not partner commission and stay out. Legacy rows keep their stored basis and percentage.
    public byte[] exportCommissions() {
        var company = currentCompany.resolve();
        List<String[]> rows = new java.util.ArrayList<>();
        CommissionRecord.<CommissionRecord>list("partner.company = ?1 order by id", company).forEach(record ->
                rows.add(new String[] {
                        formatDate(record.order.orderDate),
                        sanitizeFormula(record.partner.displayName()),
                        String.valueOf(record.order.id),
                        "Altbestand", "", "", formatMoney(record.commissionPercentUsed),
                        formatMoney(record.orderValue), formatMoney(record.commissionValue), "", "" }));
        CommissionMovement.<CommissionMovement>list("company = ?1 and account = ?2 order by createdAt, id", company,
                CommissionMovement.Account.PARTNER).forEach(movement -> rows.add(new String[] {
                        formatDate(movement.createdAt.atZone(VIENNA).toLocalDate()),
                        sanitizeFormula(movement.partner.displayName()),
                        movement.order == null ? "" : String.valueOf(movement.order.id),
                        KIND_LABELS.get(movement.kind),
                        formatMoney(movement.pp), formatMoney(movement.qp),
                        movement.ratePercent == null ? "" : formatMoney(movement.ratePercent),
                        "", formatMoney(movement.amount),
                        movement.status == CommissionMovement.Status.VORLAEUFIG ? "vorläufig" : "abgerechnet",
                        sanitizeFormula(movement.reason == null ? "" : movement.reason) }));
        return writeCsv(new String[] { "Datum", "Partner", "Bestell-Nr", "Art", "PP", "QP", "Satz %", "Basiswert",
                        "Provision", "Status", "Grund" }, rows, row -> row);
    }

    static final java.time.ZoneId VIENNA = java.time.ZoneId.of("Europe/Vienna");

    static final Map<CommissionMovement.Kind, String> KIND_LABELS = Map.of(
            CommissionMovement.Kind.SALE, "Verkauf",
            CommissionMovement.Kind.CORRECTION, "Korrektur",
            CommissionMovement.Kind.POOL_IN, "Zufluss",
            CommissionMovement.Kind.POOL_USE, "Verwendung");

    // Prefixes values that would be interpreted as a spreadsheet formula (leading
    // =, +, -, or @) with an apostrophe so Excel renders them as literal text -
    // partner/Kunde names are free text and not otherwise validated.
    private static String sanitizeFormula(String value) {
        if (value != null && !value.isEmpty() && "=+-@".indexOf(value.charAt(0)) >= 0) {
            return "'" + value;
        }
        return value;
    }

    // German-locale Excel expects a decimal comma; no thousands grouping (BigDecimal
    // plain string, so scale/precision from the entity column is preserved exactly).
    private static String formatMoney(BigDecimal value) {
        return value.toPlainString().replace('.', ',');
    }

    private static String formatDate(LocalDate date) {
        return date.format(GERMAN_DATE);
    }

    private <T> byte[] writeCsv(String[] header, List<T> rows, Function<T, String[]> toRow) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            out.write(UTF8_BOM);
            try (CSVWriter writer = new CSVWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8),
                    ';', CSVWriter.DEFAULT_QUOTE_CHARACTER, CSVWriter.DEFAULT_ESCAPE_CHARACTER, CSVWriter.DEFAULT_LINE_END)) {
                writer.writeNext(header);
                for (T row : rows) {
                    writer.writeNext(toRow.apply(row));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }
}
