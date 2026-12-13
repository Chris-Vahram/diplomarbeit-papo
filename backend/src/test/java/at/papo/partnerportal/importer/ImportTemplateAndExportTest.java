package at.papo.partnerportal.importer;

import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.product.Product;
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
    }

    @Test
    void partnerExportReimportsTextExactly() {
        String number = "RT-" + (System.nanoTime() % 1_000_000);
        String lastName = "Müller\\Schütz \"Nord\"; Süd";
        String csv = "Partnernummer;Vorname;Nachname;Straße und Hausnummer;PLZ;Ort;Land;Steuerland;Steuerart;"
                + "Steueridentifikationswert;Telefon;Provision (%)\n"
                + number + ";Anna;\"Müller\\Schütz \"\"Nord\"\"; Süd\";Gasse 1;4020;Linz;Österreich;AT;UID;ATU45678903;"
                + "'+43 1 234;7,5\n";
        importCsv("partners", csv.getBytes(StandardCharsets.UTF_8), partnerImport, null);
        Partner created = partner(number);
        assertEquals(lastName, created.lastName);
        assertEquals("+43 1 234", created.phone);

        String export = new String(given().auth().oauth2(company()).when().get("/api/company/partners/export")
                .then().statusCode(200).extract().asByteArray(), StandardCharsets.UTF_8);
        assertTrue(export.startsWith("\uFEFF\"Partnernummer\";\"Anrede\";"), export.lines().findFirst().orElse(""));
        String copy = number + "-K";
        String reimport = export.lines().limit(1).collect(Collectors.joining()) + "\n"
                + export.lines().filter(line -> line.startsWith("\"" + number + "\";"))
                        .findFirst().orElseThrow().replace(number, copy) + "\n";
        assertTrue(reimport.contains("'+43 1 234"));
        importCsv("partners", reimport.getBytes(StandardCharsets.UTF_8), partnerImport, null);
        Partner again = partner(copy);
        assertEquals(lastName, again.lastName);
        assertEquals("+43 1 234", again.phone);
        assertEquals(new BigDecimal("7.5"), again.commissionPercent.stripTrailingZeros());

        String foreign = new String(given().auth().oauth2(tokens.tokenFor("company-zwei", "company-zwei"))
                .when().get("/api/company/partners/export").then().statusCode(200).extract().asByteArray(),
                StandardCharsets.UTF_8);
        assertFalse(foreign.contains(number));
    }

    @Test
    void articleExportKeepsFourDecimalNetPricesAndRejectsGross() {
        String number = "RTA-" + (System.nanoTime() % 1_000_000);
        String csv = "Artikelnummer;Name;Preis AT;Steuersatz AT (%);Preis DE;Steuersatz DE (%);Produktgruppe\n"
                + number + ";Netto-Artikel;10,1234;20;11,5678;19;B\n";
        importCsv("products", csv.getBytes(StandardCharsets.UTF_8), productImport, "NET");

        String export = new String(given().auth().oauth2(company()).when().get("/api/company/products/export")
                .then().statusCode(200).extract().asByteArray(), StandardCharsets.UTF_8);
        String header = export.lines().findFirst().orElseThrow();
        assertTrue(header.contains("\"Nettopreis AT\""), header);
        String line = export.lines().filter(l -> l.contains(number)).findFirst().orElseThrow();
        assertTrue(line.contains("10,1234") && line.contains("11,5678"), line);

        String copy = number + "-K";
        byte[] reimport = (header + "\n" + line.replace(number, copy) + "\n").getBytes(StandardCharsets.UTF_8);
        Map<String, String> mapping = previewMapping("products", "export.csv", reimport, productImport);
        commit("products", "export.csv", reimport, mapping, "GROSS").then().statusCode(400);
        assertEquals(0, QuarkusTransaction.requiringNew().call(() -> Product.count("articleNumber", copy)));
        commit("products", "export.csv", reimport, mapping, "NET").then().statusCode(200).body("acceptedCount", is(1));
        Product stored = QuarkusTransaction.requiringNew()
                .call(() -> Product.<Product>find("articleNumber", copy).firstResult());
        assertEquals(new BigDecimal("10.1234"), stored.netPriceAt);
        assertEquals(new BigDecimal("11.5678"), stored.netPriceDe);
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

    private void importCsv(String type, byte[] csv, ImportDefinition definition, String priceType) {
        Map<String, String> mapping = previewMapping(type, "daten.csv", csv, definition);
        commit(type, "daten.csv", csv, mapping, priceType).then().statusCode(200)
                .body("rejectedCount", is(0)).body("acceptedCount", is(1));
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
