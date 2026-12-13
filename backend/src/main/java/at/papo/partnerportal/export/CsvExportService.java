package at.papo.partnerportal.export;

import at.papo.partnerportal.commission.CommissionRecord;
import at.papo.partnerportal.commission.CommissionService;
import at.papo.partnerportal.business.BusinessTaxIdentifierType;
import at.papo.partnerportal.importer.ImportField;
import at.papo.partnerportal.importer.PartnerImportDefinition;
import at.papo.partnerportal.importer.ProductImportDefinition;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.order.Order;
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
import java.util.HashMap;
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

    @Inject
    PartnerImportDefinition partnerImport;

    @Inject
    ProductImportDefinition productImport;

    // Partner/article export in import format and column order (add-import-template-and-export D3):
    // headers are the import labels, so the file maps automatically when imported again.
    public byte[] exportPartners() {
        List<Partner> partners = Partner.list("company = ?1 order by partnerNumber", currentCompany.resolve());
        return writeImportCsv(partnerImport.fields(), Map.of(), partners, p -> {
            Map<String, String> v = new HashMap<>();
            v.put("partnerNumber", p.partnerNumber);
            v.put("salutation", p.salutation == null ? null : p.salutation.name());
            v.put("titlePrefix", p.titlePrefix);
            v.put("firstName", p.firstName);
            v.put("lastName", p.lastName);
            v.put("titleSuffix", p.titleSuffix);
            v.put("companyName", p.companyName);
            if (p.address != null) {
                v.put("street", p.address.street);
                v.put("postalCode", p.address.postalCode);
                v.put("city", p.address.city);
                v.put("country", p.address.country);
            }
            if (p.taxIdentifier != null) {
                v.put("taxCountry", p.taxIdentifier.country);
                v.put("taxIdentifierType", p.taxIdentifier.type == BusinessTaxIdentifierType.VAT_ID ? "UID"
                        : p.taxIdentifier.type == null ? null : "STEUERNUMMER");
                v.put("taxIdentifierValue", p.taxIdentifier.value);
            }
            v.put("email", p.email);
            v.put("phone", p.phone);
            v.put("commissionPercent", plainNumber(p.commissionPercent));
            v.put("active", p.active ? "ja" : "nein");
            return v;
        });
    }

    public byte[] exportProducts() {
        List<Product> products = Product.list("company = ?1 order by articleNumberNormalized", currentCompany.resolve());
        // Prices are net master values; the header says so, and a net-labelled column cannot be
        // imported as gross (ProductImportResource).
        return writeImportCsv(productImport.fields(), Map.of("price", "Nettopreis AT", "priceDe", "Nettopreis DE"),
                products, a -> {
                    Map<String, String> v = new HashMap<>();
                    v.put("articleNumber", a.articleNumber);
                    v.put("name", a.name);
                    v.put("price", a.netPriceAt == null ? null : formatMoney(a.netPriceAt));
                    v.put("taxRate", plainNumber(a.taxRatePercent));
                    v.put("priceDe", a.netPriceDe == null ? null : formatMoney(a.netPriceDe));
                    v.put("taxRateDe", plainNumber(a.taxRateDe));
                    v.put("pp", plainNumber(a.pp));
                    v.put("qp", plainNumber(a.qp));
                    v.put("productGroup", a.productGroup == null ? null : a.productGroup.name());
                    v.put("specialistArea", a.specialistArea == null ? null : a.specialistArea.code);
                    v.put("description", a.description);
                    v.put("available", a.available ? "ja" : "nein");
                    v.put("category", a.articleCategory == null ? null : a.articleCategory.name);
                    v.put("imageUrl", a.imageUrl);
                    return v;
                });
    }

    private <T> byte[] writeImportCsv(List<ImportField> fields, Map<String, String> headerOverrides, List<T> rows,
            Function<T, Map<String, String>> values) {
        String[] header = fields.stream().map(f -> headerOverrides.getOrDefault(f.key(), f.label()))
                .toArray(String[]::new);
        return writeCsv(header, rows, row -> {
            Map<String, String> v = values.apply(row);
            return fields.stream().map(f -> {
                String value = v.get(f.key());
                return value == null ? "" : sanitizeFormula(value);
            }).toArray(String[]::new);
        });
    }

    private static String plainNumber(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    public byte[] exportOrders() {
        List<Order> orders = Order.list("partner.company = ?1 order by id", currentCompany.resolve());
        Map<Long, CommissionRecord> commissionsByOrderId = commissionService.findForOrders(orders);

        return writeCsv(new String[] { "Datum", "Partner", "Kunde", "Wert brutto", "Netto", "USt", "Provision %",
                        "Provision", "Status" },
                orders, order -> {
                    CommissionRecord commission = commissionsByOrderId.get(order.id);
                    return new String[] {
                            formatDate(order.orderDate),
                            sanitizeFormula(order.partner.displayName()),
                            sanitizeFormula(kundeName(order)),
                            formatMoney(order.orderValue),
                            formatMoney(order.netValue),
                            formatMoney(order.taxValue),
                            commission != null ? formatMoney(commission.commissionPercentUsed) : "",
                            commission != null ? formatMoney(commission.commissionValue) : "",
                            STATUS_LABELS.get(order.status),
                    };
                });
    }

    // Only orders with a commission record - settlement-ready sheet, not an order log (design.md).
    // Basiswert is the stored commission basis: net since add-article-tax-rate, gross on older records.
    public byte[] exportCommissions() {
        List<CommissionRecord> records = CommissionRecord.list("partner.company = ?1 order by id", currentCompany.resolve());

        return writeCsv(new String[] { "Partner", "Bestell-Nr", "Wert brutto", "Netto", "USt", "Basiswert",
                        "Provision %", "Provision" },
                records, record -> new String[] {
                        sanitizeFormula(record.partner.displayName()),
                        String.valueOf(record.order.id),
                        formatMoney(record.order.orderValue),
                        formatMoney(record.order.netValue),
                        formatMoney(record.order.taxValue),
                        formatMoney(record.orderValue),
                        formatMoney(record.commissionPercentUsed),
                        formatMoney(record.commissionValue),
                });
    }

    private static String kundeName(Order order) {
        String firstName = order.kunde.firstName;
        return (firstName != null && !firstName.isBlank() ? firstName + " " : "") + order.kunde.lastName;
    }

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
