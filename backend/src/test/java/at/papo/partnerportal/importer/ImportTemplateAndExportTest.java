package at.papo.partnerportal.importer;

import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.product.ProductImage;
import at.papo.partnerportal.support.KeycloakTestTokens;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.builder.MultiPartSpecBuilder;
import io.restassured.response.Response;
import jakarta.inject.Inject;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class ImportTemplateAndExportTest {

    @Inject
    KeycloakTestTokens tokens;

    @Inject
    PartnerImportDefinition partnerImport;

    @Inject
    ProductImportDefinition productImport;

    @Test
    void partnerTemplateHasHeaderOnlyDataSheetAndDescriptions() throws Exception {
        byte[] xlsx = given().auth().oauth2(company()).when().get("/api/company/import/partners/template")
                .then().statusCode(200).header("Content-Disposition", is("attachment; filename=\"PAPO-Importvorlage-Partner.xlsx\""))
                .extract().asByteArray();
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            Sheet data = workbook.getSheetAt(0);
            assertEquals("Daten", data.getSheetName());
            assertEquals(0, data.getLastRowNum());
            List<String> labels = partnerImport.fields().stream().map(ImportField::label).toList();
            assertEquals(labels, cells(data.getRow(0), labels.size()));
            assertEquals("@", data.getColumnStyle(0).getDataFormatString());
            Sheet columns = workbook.getSheet("Spalten");
            assertEquals(labels.size(), columns.getLastRowNum());
            assertEquals("ja", columns.getRow(1).getCell(1).getStringCellValue());
            assertFalse(columns.getRow(1).getCell(2).getStringCellValue().isBlank());
        }
        // Unchanged template imports nothing.
        given().auth().oauth2(company()).multiPart("file", "vorlage.xlsx", xlsx)
                .when().post("/api/company/import/partners/preview")
                .then().statusCode(200).body("totalRows", is(0));
    }

    @Test
    void filledArticleTemplateImportsWithAutomaticMappingAndLeadingZeros() throws Exception {
        byte[] xlsx = given().auth().oauth2(company()).when().get("/api/company/import/products/template")
                .then().statusCode(200).extract().asByteArray();
        String number = "000" + (System.nanoTime() % 1_000_000);
        Map<String, String> row = Map.of("Artikelnummer", number, "Name", "Vorlagenartikel", "Preis AT", "12,5",
                "Produktgruppe", "A");
        byte[] filled;
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsx));
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet data = workbook.getSheetAt(0);
            Row header = data.getRow(0);
            Row values = data.createRow(1);
            for (int i = 0; i < header.getLastCellNum(); i++) {
                String value = row.get(header.getCell(i).getStringCellValue());
                if (value != null) {
                    var cell = values.createCell(i);
                    cell.setCellStyle(data.getColumnStyle(i));
                    cell.setCellValue(value);
                }
            }
            workbook.write(out);
            filled = out.toByteArray();
        }
        Map<String, String> mapping = previewMapping("products", "vorlage.xlsx", filled, productImport);
        commit("products", "vorlage.xlsx", filled, mapping, "NET").then().statusCode(200)
                .body("acceptedCount", is(1)).body("rejectedCount", is(0));
        assertEquals(1, QuarkusTransaction.requiringNew().call(() -> Product.count("articleNumber", number)));
        Product stored = QuarkusTransaction.requiringNew().call(() -> Product.<Product>find("articleNumber", number).firstResult());
        org.junit.jupiter.api.Assertions.assertNull(stored.qualifiesOwnership);
        org.junit.jupiter.api.Assertions.assertNull(stored.requiresInstruction);
    }

    @Test
    void partnerExportReimportsTextExactly() throws Exception {
        String number = "RT-" + (System.nanoTime() % 1_000_000);
        String lastName = "Müller\\Schütz \"Nord\"; Süd";
        byte[] seed = workbook(List.of("Partnernummer", "Vorname", "Nachname", "Straße und Hausnummer", "PLZ", "Ort",
                "Land", "Steuerland", "Steuerart", "Steueridentifikationswert", "Telefon"),
                List.of(number, "Anna", lastName, "Gasse 1", "0420", "Linz", "Österreich", "AT", "UID", "ATU45678903",
                        "+43 1 234"));
        importFile("partners", seed, partnerImport, null);
        assertEquals(lastName, partner(number).lastName);

        byte[] export = given().auth().oauth2(company()).when().get("/api/company/partners/export")
                .then().statusCode(200).extract().asByteArray();
        String copy = number + "-K";
        byte[] reimport = onlyRow(export, number, copy);
        importFile("partners", reimport, partnerImport, null);
        Partner again = partner(copy);
        assertEquals(lastName, again.lastName);
        assertEquals("+43 1 234", again.phone);
        assertEquals("0420", again.address.postalCode);
        // The career level column is informative: exported, but not read back.
        assertTrue(dataValues(export).contains("Stufe 1"));
        assertEquals("Stufe 1", QuarkusTransaction.requiringNew().call(() ->
                Partner.<Partner>find("partnerNumber", copy).firstResult().careerLevel.name));

        byte[] foreign = given().auth().oauth2(tokens.tokenFor("company-zwei", "company-zwei"))
                .when().get("/api/company/partners/export").then().statusCode(200).extract().asByteArray();
        assertFalse(dataValues(foreign).contains(number));
    }

    @Test
    void articleExportKeepsFourDecimalNetPricesLeadingZerosAndRejectsGross() throws Exception {
        String number = "00" + (System.nanoTime() % 1_000_000);
        byte[] seed = workbook(List.of("Artikelnummer", "Name", "Preis AT", "Steuersatz AT (%)", "Preis DE",
                "Steuersatz DE (%)", "Produktgruppe"), List.of(number, "=SUMME(1;2)", "10,1234", "20", "11,5678", "19", "B"));
        importFile("products", seed, productImport, "NET");

        byte[] export = given().auth().oauth2(company()).when().get("/api/company/products/export")
                .then().statusCode(200).extract().asByteArray();
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(export))) {
            Row header = workbook.getSheetAt(0).getRow(0);
            assertEquals("Nettopreis AT", header.getCell(2).getStringCellValue());
            Row row = findRow(workbook.getSheetAt(0), number);
            assertEquals("10,1234", row.getCell(2).getStringCellValue());
            assertEquals("Offen", row.getCell(header.getLastCellNum() - 2).getStringCellValue());
            assertEquals("Offen", row.getCell(header.getLastCellNum() - 1).getStringCellValue());
            // Formula-like text stays a plain string cell.
            assertEquals(org.apache.poi.ss.usermodel.CellType.STRING, row.getCell(1).getCellType());
        }

        String copy = number + "1";
        byte[] reimport = onlyRow(export, number, copy);
        Map<String, String> mapping = previewMapping("products", "export.xlsx", reimport, productImport);
        commit("products", "export.xlsx", reimport, mapping, "GROSS").then().statusCode(400);
        assertEquals(0, QuarkusTransaction.requiringNew().call(() -> Product.count("articleNumber", copy)));
        commit("products", "export.xlsx", reimport, mapping, "NET").then().statusCode(200).body("acceptedCount", is(1));
        Product stored = QuarkusTransaction.requiringNew()
                .call(() -> Product.<Product>find("articleNumber", copy).firstResult());
        assertEquals(new BigDecimal("10.1234"), stored.netPriceAt);
        assertEquals(new BigDecimal("11.5678"), stored.netPriceDe);
        assertEquals("=SUMME(1;2)", stored.name);
        org.junit.jupiter.api.Assertions.assertNull(stored.qualifiesOwnership);
        org.junit.jupiter.api.Assertions.assertNull(stored.requiresInstruction);
    }

    @Test
    void classificationColumnsSurviveExcelExportAndReimport() throws Exception {
        String number = "FLAGRT-" + System.nanoTime();
        byte[] source = workbook(List.of("Artikelnummer", "Name", "Preis AT", "Produktgruppe",
                        "Fachbereich (Kürzel)", "Besitz qualifiziert", "Einschulung erforderlich"),
                List.of(number, "Einstufung", "10", "A", "EL", "Ja", "Nein"));
        importFile("products", source, productImport, "NET");
        byte[] export = given().auth().oauth2(company()).get("/api/company/products/export")
                .then().statusCode(200).extract().asByteArray();
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(export))) {
            Row header = workbook.getSheetAt(0).getRow(0);
            Row row = findRow(workbook.getSheetAt(0), number);
            int end = header.getLastCellNum();
            assertEquals("Besitz qualifiziert", header.getCell(end - 2).getStringCellValue());
            assertEquals("Einschulung erforderlich", header.getCell(end - 1).getStringCellValue());
            assertEquals("Ja", row.getCell(end - 2).getStringCellValue());
            assertEquals("Nein", row.getCell(end - 1).getStringCellValue());
        }
        String copy = number + "1";
        importFile("products", onlyRow(export, number, copy), productImport, "NET");
        Product stored = QuarkusTransaction.requiringNew()
                .call(() -> Product.<Product>find("articleNumber", copy).firstResult());
        assertEquals(Boolean.TRUE, stored.qualifiesOwnership);
        assertEquals(Boolean.FALSE, stored.requiresInstruction);
    }

    @Test
    void importedInternalImageReferenceLinksTheImage() throws Exception {
        long imageId = QuarkusTransaction.requiringNew().call(() -> {
            ProductImage image = new ProductImage();
            image.company = at.papo.partnerportal.support.TestCompanies.one();
            image.data = new byte[] { (byte) 0x89, 'P', 'N', 'G' };
            image.contentType = "image/png";
            image.filename = "bild.png";
            image.sizeBytes = 4;
            image.uploadedAt = java.time.Instant.now();
            image.persist();
            return image.id;
        });
        String number = "IMG-" + (System.nanoTime() % 1_000_000);
        byte[] file = workbook(List.of("Artikelnummer", "Name", "Preis AT", "Produktgruppe", "Bild-URL"),
                List.of(number, "Bildartikel", "5", "A", "/product-images/" + imageId));
        importFile("products", file, productImport, "NET");
        Long linked = QuarkusTransaction.requiringNew().call(() -> {
            Product product = Product.<Product>find("articleNumber", number).firstResult();
            return product.image == null ? null : product.image.id;
        });
        assertEquals(imageId, linked);
    }

    @Test
    void partnerRoleCannotDownloadTemplatesOrExports() {
        String partner = tokens.tokenFor("partner-demo", "partner-demo");
        for (String path : List.of("/api/company/import/partners/template", "/api/company/import/products/template",
                "/api/company/partners/export", "/api/company/products/export")) {
            given().auth().oauth2(partner).when().get(path).then().statusCode(403);
        }
    }

    private String company() {
        return tokens.tokenFor("company-demo", "company-demo");
    }

    private static List<String> cells(Row row, int size) {
        return java.util.stream.IntStream.range(0, size).mapToObj(i -> row.getCell(i).getStringCellValue()).toList();
    }

    private Partner partner(String number) {
        return QuarkusTransaction.requiringNew().call(() -> Partner.<Partner>find("partnerNumber", number).firstResult());
    }

    private void importFile(String type, byte[] xlsx, ImportDefinition definition, String priceType) {
        Map<String, String> mapping = previewMapping(type, "daten.xlsx", xlsx, definition);
        commit(type, "daten.xlsx", xlsx, mapping, priceType).then().statusCode(200)
                .body("rejectedCount", is(0)).body("acceptedCount", is(1));
    }

    private static byte[] workbook(List<String> headers, List<String> values) throws Exception {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Daten");
            Row header = sheet.createRow(0);
            Row row = sheet.createRow(1);
            for (int i = 0; i < headers.size(); i++) {
                header.createCell(i).setCellValue(headers.get(i));
                row.createCell(i).setCellValue(values.get(i));
            }
            workbook.write(out);
            return out.toByteArray();
        }
    }

    private static Row findRow(Sheet sheet, String firstCell) {
        for (Row row : sheet) {
            if (row.getCell(0) != null && firstCell.equals(row.getCell(0).getStringCellValue())) {
                return row;
            }
        }
        throw new AssertionError("Zeile " + firstCell + " fehlt");
    }

    // Keeps the header and the row of one record (renumbered), like a user editing the export.
    private static byte[] onlyRow(byte[] export, String number, String newNumber) throws Exception {
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(export));
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.getSheetAt(0);
            Row keep = findRow(sheet, number);
            for (int i = sheet.getLastRowNum(); i >= 1; i--) {
                Row row = sheet.getRow(i);
                if (row != null && row != keep) {
                    sheet.removeRow(row);
                }
            }
            keep.getCell(0).setCellValue(newNumber);
            workbook.write(out);
            return out.toByteArray();
        }
    }

    private static String dataValues(byte[] xlsx) throws Exception {
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            StringBuilder all = new StringBuilder();
            workbook.getSheetAt(0).forEach(row -> row.forEach(cell -> all.append(cell.toString()).append('|')));
            return all.toString();
        }
    }

    // Uses the server's suggested mapping, as the import screen does.
    private Map<String, String> previewMapping(String type, String filename, byte[] file, ImportDefinition definition) {
        Map<String, String> suggested = given().auth().oauth2(company()).multiPart("file", filename, file)
                .when().post("/api/company/import/" + type + "/preview")
                .then().statusCode(200).extract().jsonPath().getMap("suggestedMapping", String.class, String.class);
        return suggested.entrySet().stream().filter(e -> e.getValue() != null)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private Response commit(String type, String filename, byte[] file, Map<String, String> mapping, String priceType) {
        String json;
        try {
            json = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(mapping);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        var request = given().auth().oauth2(company()).multiPart("file", filename, file)
                .multiPart(new MultiPartSpecBuilder(json).controlName("mapping").charset(StandardCharsets.UTF_8)
                        .mimeType("text/plain").build());
        if (priceType != null) {
            request = request.multiPart("priceType", priceType);
        }
        return request.when().post("/api/company/import/" + type + "/commit");
    }
}
