package at.papo.partnerportal.export;

import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.customer.DoiStatus;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.customer.KundeOrigin;
import at.papo.partnerportal.security.CurrentCompany;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Path("/api/company/customers/export")
@RolesAllowed("company")
@Consumes(MediaType.APPLICATION_JSON)
public class CustomerExportResource {
    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final String[] HEADERS = {"Partnernummer", "Kundentyp", "Firmenname", "Anrede", "Vorname", "Nachname",
            "E-Mail", "Telefon", "Rechnungsstraße und Hausnummer", "Rechnungs-PLZ", "Rechnungsort", "Rechnungsland",
            "Lieferstraße und Hausnummer", "Liefer-PLZ", "Lieferort", "Lieferland", "Sprache", "Anlagedatum", "DOI-Status", "Herkunft"};
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy").withZone(ZoneId.of("Europe/Vienna"));

    @Inject CurrentCompany currentCompany;

    @POST
    @Produces(XLSX)
    public Response export(@NotNull @Valid CustomerExportRequest request) {
        var company = currentCompany.resolve();
        List<Kunde> customers = request.customerIds().isEmpty() ? List.of()
                // Confirmed portal customers and the own customers "Eigenbedarf" (partner-own-order, no DOI).
                : Kunde.<Kunde>find("select k from Kunde k join fetch k.ownerPartner p where p.company = ?1 "
                        + "and ((k.origin = ?2 and k.doiStatus = ?3) or k.origin = ?5) and k.id in ?4 "
                        + "order by p.partnerNumber, k.id", company, KundeOrigin.PORTAL, DoiStatus.BESTAETIGT,
                        request.customerIds().stream().distinct().toList(), KundeOrigin.SELF).list();
        return Response.ok(workbook(customers)).type(XLSX)
                .header("Content-Disposition", "attachment; filename=\"PAPO-Endkunden.xlsx\"")
                .header("Cache-Control", "no-store").build();
    }

    private static byte[] workbook(List<Kunde> customers) {
        try (SXSSFWorkbook workbook = new SXSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            workbook.setCompressTempFiles(true);
            Sheet sheet = workbook.createSheet("Daten");
            CellStyle text = workbook.createCellStyle();
            text.setDataFormat(workbook.createDataFormat().getFormat("@"));
            Row header = sheet.createRow(0);
            for (int i = 0; i < HEADERS.length; i++) {
                header.createCell(i).setCellValue(HEADERS[i]);
                sheet.setDefaultColumnStyle(i, text);
                sheet.setColumnWidth(i, Math.min(60, Math.max(14, HEADERS[i].length() + 3)) * 256);
            }
            for (int r = 0; r < customers.size(); r++) {
                Kunde k = customers.get(r);
                Address billing = k.address == null ? new Address() : k.address;
                Address delivery = k.deliveryAddress == null ? new Address() : k.deliveryAddress;
                String[] values = {k.ownerPartner.partnerNumber, k.customerType == null ? null : k.customerType.label, k.companyName,
                        k.salutation == null ? null : k.salutation.label, k.firstName,
                        k.lastName, k.email, k.phone, billing.street, billing.postalCode, billing.city, billing.country,
                        delivery.street, delivery.postalCode, delivery.city, delivery.country, k.language == null ? null : k.language.name(),
                        k.createdAt == null ? null : DATE.format(k.createdAt),
                        k.origin == KundeOrigin.SELF ? null : "Bestätigt",
                        k.origin == KundeOrigin.SELF ? "Eigenbedarf" : "Portal"};
                Row row = sheet.createRow(r + 1);
                for (int c = 0; c < values.length; c++) {
                    if (values[c] == null || values[c].isEmpty()) continue;
                    var cell = row.createCell(c);
                    cell.setCellStyle(text);
                    cell.setCellValue(values[c]);
                }
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new ApiException(500, "Der Kundenexport konnte nicht erstellt werden.");
        }
    }
}
