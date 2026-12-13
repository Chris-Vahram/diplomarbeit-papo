package at.papo.partnerportal.importer;

import jakarta.ws.rs.core.Response;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;

// Import workbook (add-import-template-and-export D2/D3): sheet 1 "Daten" holds the header row and,
// for an export, one row per record (the importer reads sheet 1); sheet 2 "Spalten" describes every
// column. All data cells are text cells: leading zeros survive Excel and nothing is a formula.
final class ImportTemplate {

    static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private ImportTemplate() {
    }

    static Response download(byte[] xlsx, String filename) {
        return Response.ok(xlsx).type(XLSX)
                .header("Content-Disposition", "attachment; filename=\"" + filename + "\"")
                .header("Cache-Control", "no-store")
                .build();
    }

    static byte[] build(List<ImportField> fields) {
        return build(fields, Map.of(), List.of());
    }

    static byte[] build(List<ImportField> fields, Map<String, String> headerOverrides, List<Map<String, String>> rows) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Font bold = workbook.createFont();
            bold.setBold(true);
            CellStyle header = workbook.createCellStyle();
            header.setFont(bold);
            // Text format keeps leading zeros and "+" in numbers, PLZ and phone numbers.
            CellStyle text = workbook.createCellStyle();
            text.setDataFormat(workbook.createDataFormat().getFormat("@"));

            Sheet data = workbook.createSheet("Daten");
            Row headerRow = data.createRow(0);
            for (int i = 0; i < fields.size(); i++) {
                var cell = headerRow.createCell(i);
                cell.setCellValue(headerOverrides.getOrDefault(fields.get(i).key(), fields.get(i).label()));
                cell.setCellStyle(header);
                data.setDefaultColumnStyle(i, text);
                data.setColumnWidth(i, Math.max(14, fields.get(i).label().length() + 4) * 256);
            }

            for (int r = 0; r < rows.size(); r++) {
                Row row = data.createRow(r + 1);
                for (int i = 0; i < fields.size(); i++) {
                    String value = rows.get(r).get(fields.get(i).key());
                    if (value != null && !value.isEmpty()) {
                        var cell = row.createCell(i);
                        cell.setCellStyle(text);
                        cell.setCellValue(value);
                    }
                }
            }

            Sheet columns = workbook.createSheet("Spalten");
            String[] titles = { "Spalte", "Pflicht", "Beschreibung", "Beispiel" };
            Row titleRow = columns.createRow(0);
            for (int i = 0; i < titles.length; i++) {
                var cell = titleRow.createCell(i);
                cell.setCellValue(titles[i]);
                cell.setCellStyle(header);
            }
            for (int r = 0; r < fields.size(); r++) {
                ImportField field = fields.get(r);
                Row row = columns.createRow(r + 1);
                row.createCell(0).setCellValue(headerOverrides.getOrDefault(field.key(), field.label()));
                row.createCell(1).setCellValue(field.required() ? "ja" : "nein");
                row.createCell(2).setCellValue(field.description());
                var example = row.createCell(3);
                example.setCellStyle(text);
                example.setCellValue(field.example());
            }
            columns.setColumnWidth(0, 28 * 256);
            columns.setColumnWidth(1, 9 * 256);
            columns.setColumnWidth(2, 90 * 256);
            columns.setColumnWidth(3, 24 * 256);

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
