package at.papo.partnerportal.importer;

import at.papo.partnerportal.support.KeycloakTestTokens;
import io.quarkus.test.junit.QuarkusTest;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import jakarta.inject.Inject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;

@QuarkusTest
class PartnerImportResourceTest {

    @Inject
    KeycloakTestTokens tokens;

    // ASCII-only header name here — the "mapping" multipart text part isn't
    // decoded as UTF-8, so a non-ASCII value like "Straße" wouldn't round-trip
    // and would break these commit-flow tests for a reason unrelated to what
    // they check (address umlaut decoding is covered by commitDecodesIso88591FileWithUmlauts).
    private static final String ADDRESS_MAPPING = "\"street\":\"Strasse\","
            + "\"postalCode\":\"PLZ\",\"city\":\"Ort\",\"country\":\"Land\"";
    private static final String TAX_MAPPING = "\"taxCountry\":\"Steuerland\",\"taxIdentifierType\":\"Steuerart\","
            + "\"taxIdentifierValue\":\"Steuernummer\"";

    @Test
    void previewSuggestsMappingFromKnownHeaderNames() {
        String token = tokens.tokenFor("company-demo", "company-demo");
        byte[] csv = ("Partnernummer,Vorname,Nachname,Firma,Straße und Hausnummer,PLZ,Ort,Land,Provision\n"
                + "P-9001,Anna,Berger,Testfirma,Teststr. 1,4020,Linz,Österreich,7.5\n")
                .getBytes(StandardCharsets.UTF_8);

        given().auth().oauth2(token)
                .multiPart("file", "partner.csv", csv, "text/csv")
                .when().post("/api/company/import/partners/preview")
                .then().statusCode(200)
                .body("suggestedMapping.partnerNumber", is("Partnernummer"))
                .body("suggestedMapping.companyName", is("Firma"))
                .body("suggestedMapping.firstName", is("Vorname"))
                .body("suggestedMapping.lastName", is("Nachname"))
                .body("suggestedMapping.street", is("Straße und Hausnummer"))
                .body("suggestedMapping.postalCode", is("PLZ"))
                .body("suggestedMapping.city", is("Ort"))
                .body("suggestedMapping.country", is("Land"))
                .body("totalRows", is(1));
    }

    @Test
    void commitAcceptsValidRowsRejectsInvalidAndDuplicateRows() {
        String token = tokens.tokenFor("company-demo", "company-demo");
        // Row 1: valid new partner. Row 2: missing name. Row 3: duplicate of seeded PARTNER-DEMO.
        String csvText = "Nr,Name,Strasse,PLZ,Ort,Land,Steuerland,Steuerart,Steuernummer,Provision\n"
                + "P-9002,Neupartner,Teststraße 1,4020,Linz,Österreich,AT,VAT_ID,ATU45678901,8\n"
                + ",Ohne Nummer,Teststraße 1,4020,Linz,Österreich,AT,VAT_ID,ATU45678902,5\n"
                + "PARTNER-DEMO,Duplikat,Teststraße 1,4020,Linz,Österreich,AT,VAT_ID,ATU45678903,10\n";
        byte[] csv = csvText.getBytes(StandardCharsets.UTF_8);
        String mapping = "{\"partnerNumber\":\"Nr\",\"companyName\":\"Name\",\"firstName\":\"Name\",\"lastName\":\"Name\"," + ADDRESS_MAPPING
                + "," + TAX_MAPPING + ",\"commissionPercent\":\"Provision\"}";

        given().auth().oauth2(token)
                .multiPart("file", "partner.csv", csv, "text/csv")
                .multiPart("mapping", mapping)
                .when().post("/api/company/import/partners/commit")
                .then().statusCode(200)
                .body("totalRows", is(3))
                .body("acceptedCount", is(1))
                .body("rejectedCount", is(2));

        given().auth().oauth2(token)
                .when().get("/api/company/partners")
                .then().statusCode(200)
                .body("find { it.partnerNumber == 'P-9002' }.name", is("Neupartner"))
                .body("find { it.partnerNumber == 'P-9002' }.taxIdentifier.value", is("ATU45678901"));
    }

    @Test
    void commitRejectsDuplicatePartnerNumberDifferingOnlyInCase() {
        String token = tokens.tokenFor("company-demo", "company-demo");
        // Seeded demo partner's canonical number is "PARTNER-DEMO" — mixed-case
        // "partner-demo" must still be caught as a duplicate after canonicalization.
        String csvText = "Nr,Name,Strasse,PLZ,Ort,Land,Steuerland,Steuerart,Steuernummer,Provision\n"
                + "partner-demo,Kleinschreibung,Teststraße 1,4020,Linz,Österreich,AT,VAT_ID,ATU45678904,5\n";
        byte[] csv = csvText.getBytes(StandardCharsets.UTF_8);
        String mapping = "{\"partnerNumber\":\"Nr\",\"companyName\":\"Name\",\"firstName\":\"Name\",\"lastName\":\"Name\"," + ADDRESS_MAPPING
                + "," + TAX_MAPPING + ",\"commissionPercent\":\"Provision\"}";

        given().auth().oauth2(token)
                .multiPart("file", "partner.csv", csv, "text/csv")
                .multiPart("mapping", mapping)
                .when().post("/api/company/import/partners/commit")
                .then().statusCode(200)
                .body("acceptedCount", is(0))
                .body("rejectedCount", is(1))
                .body("rows[0].errors[0]", is("Existiert bereits."));
    }

    @Test
    void commitRejectsInvalidAndPartialTaxIdentifiersPerRow() {
        String token = tokens.tokenFor("company-demo", "company-demo");
        String csvText = "Nr,Name,Strasse,PLZ,Ort,Land,Steuerland,Steuerart,Steuernummer,Provision\n"
                + "P-9010,Ungültig,Teststraße 1,4020,Linz,Österreich,AT,NATIONAL_TAX_ID,12345678,5\n"
                + "P-9011,Unvollständig,Teststraße 1,4020,Linz,Österreich,AT,,ATU12345678,5\n";
        String mapping = "{\"partnerNumber\":\"Nr\",\"companyName\":\"Name\",\"firstName\":\"Name\",\"lastName\":\"Name\",\"street\":\"Strasse\","
                + "\"postalCode\":\"PLZ\",\"city\":\"Ort\","
                + "\"country\":\"Land\"," + TAX_MAPPING + ",\"commissionPercent\":\"Provision\"}";

        given().auth().oauth2(token)
                .multiPart("file", "partner.csv", csvText.getBytes(StandardCharsets.UTF_8), "text/csv")
                .multiPart("mapping", mapping)
                .when().post("/api/company/import/partners/commit")
                .then().statusCode(200)
                .body("acceptedCount", is(0))
                .body("rejectedCount", is(2))
                .body("rows[0].errors[0]", is("Eine österreichische Steuernummer muss genau neun Ziffern enthalten."))
                .body("rows[1].errors[0]", is("Steueridentifikation muss vollständig angegeben werden."));
    }

    @Test
    void previewSuggestsMappingForUmlautHeader() {
        String token = tokens.tokenFor("company-demo", "company-demo");
        // "Strasse" (no ß) must transliterate to match the "Straße" field's own label.
        byte[] csv = "Partnernummer,Firma,Strasse,Provision\nP-9003,Testfirma,Teststr. 1,7.5\n"
                .getBytes(StandardCharsets.UTF_8);

        given().auth().oauth2(token)
                .multiPart("file", "partner.csv", csv, "text/csv")
                .when().post("/api/company/import/partners/preview")
                .then().statusCode(200)
                .body("suggestedMapping.street", is("Strasse"));
    }

    @Test
    void commitDecodesIso88591FileWithUmlauts() {
        String token = tokens.tokenFor("company-demo", "company-demo");
        // File encoded as ISO-8859-1 (German-locale Excel default), not UTF-8.
        String csvText = "Nr,Name,Strasse,PLZ,Ort,Land,Steuerland,Steuerart,Steuernummer,Provision\n"
                + "P-9004,Müller & Söhne,Teststraße 1,4020,Linz,Österreich,AT,VAT_ID,ATU45678905,5\n";
        byte[] csv = csvText.getBytes(StandardCharsets.ISO_8859_1);
        String mapping = "{\"partnerNumber\":\"Nr\",\"companyName\":\"Name\",\"firstName\":\"Name\",\"lastName\":\"Name\"," + ADDRESS_MAPPING
                + "," + TAX_MAPPING + ",\"commissionPercent\":\"Provision\"}";

        given().auth().oauth2(token)
                .multiPart("file", "partner.csv", csv, "text/csv")
                .multiPart("mapping", mapping)
                .when().post("/api/company/import/partners/commit")
                .then().statusCode(200)
                .body("acceptedCount", is(1));

        given().auth().oauth2(token)
                .when().get("/api/company/partners")
                .then().statusCode(200)
                .body("find { it.partnerNumber == 'P-9004' }.name", is("Müller & Söhne"));
    }

    @Test
    void xlsxWithBlankHeaderCellDoesNotShiftLaterColumns() {
        String token = tokens.tokenFor("company-demo", "company-demo");
        // Column 1 (between "Partnernummer" and "Ort") has no header cell at all - a
        // genuinely blank/never-written cell, not an empty string - simulating a
        // manually-edited Excel file. Column 1's data cell still holds a value.
        byte[] xlsx = buildXlsx(
                new String[] { "Partnernummer", null, "Ort" },
                new String[] { "P-9005", "Zwischenspalte", "Testort" });

        given().auth().oauth2(token)
                .multiPart("file", "partner.xlsx", xlsx,
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                .when().post("/api/company/import/partners/preview")
                .then().statusCode(200)
                .body("headers.size()", is(3))
                .body("sampleRows[0].Ort", is("Testort"));
    }

    private static byte[] buildXlsx(String[] headerCells, String[] dataCells) {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            XSSFSheet sheet = workbook.createSheet("Partner");
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headerCells.length; i++) {
                if (headerCells[i] != null) {
                    headerRow.createCell(i).setCellValue(headerCells[i]);
                }
            }
            Row dataRow = sheet.createRow(1);
            for (int i = 0; i < dataCells.length; i++) {
                dataRow.createCell(i).setCellValue(dataCells[i]);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Test
    void partnerCannotAccessImport() {
        String token = tokens.tokenFor("partner-demo", "partner-demo");

        given().auth().oauth2(token)
                .multiPart("file", "partner.csv", "a,b\n".getBytes(StandardCharsets.UTF_8), "text/csv")
                .when().post("/api/company/import/partners/preview")
                .then().statusCode(403);
    }

    @Test
    void oversizedImportIsRejectedBeforeParsingForPreviewAndCommit() {
        String token = tokens.tokenFor("company-demo", "company-demo");
        byte[] tooLarge = new byte[2 * 1024 * 1024 + 1];

        given().auth().oauth2(token)
                .multiPart("file", "partner.csv", tooLarge, "text/csv")
                .when().post("/api/company/import/partners/preview")
                .then().statusCode(413);

        given().auth().oauth2(token)
                .multiPart("file", "partner.csv", tooLarge, "text/csv")
                .multiPart("mapping", "{}")
                .when().post("/api/company/import/partners/commit")
                .then().statusCode(413);
    }

    @Test
    void personRowsAreImportedAndValidated() {
        String token = tokens.tokenFor("company-demo", "company-demo");
        String csvText = "Nr,Anrede,Vorname,Nachname,Strasse,PLZ,Ort,Land,Steuerland,Steuerart,Steuernummer,Provision\n"
                + "P-9301,Frau,Anna,Berger,Lindengasse 8,4020,Linz,Österreich,AT,VAT_ID,ATU45678911,5\n"
                + "P-9302,,Ohne,,Lindengasse 8,4020,Linz,Österreich,AT,VAT_ID,ATU45678912,5\n"
                + "P-9303,Dr.,Max,Muster,Lindengasse 8,4020,Linz,Österreich,AT,VAT_ID,ATU45678913,5\n";
        String mapping = "{\"partnerNumber\":\"Nr\",\"salutation\":\"Anrede\",\"firstName\":\"Vorname\","
                + "\"lastName\":\"Nachname\"," + ADDRESS_MAPPING + "," + TAX_MAPPING + ",\"commissionPercent\":\"Provision\"}";
        given().auth().oauth2(token)
                .multiPart("file", "partner.csv", csvText.getBytes(StandardCharsets.UTF_8), "text/csv")
                .multiPart("mapping", mapping)
                .when().post("/api/company/import/partners/commit")
                .then().statusCode(200)
                .body("acceptedCount", is(1))
                .body("rows[1].errors[0]", is("Nachname fehlt."))
                .body("rows[2].errors[0]", is("Bitte eine gültige Anrede wählen."));
        given().auth().oauth2(token).when().get("/api/company/partners").then().statusCode(200)
                .body("find { it.partnerNumber == 'P-9301' }.name", is("Anna Berger"))
                .body("find { it.partnerNumber == 'P-9301' }.address.street", is("Lindengasse 8"));
    }

    @Test
    void commissionsAboveOneHundredAreRowErrors() {
        String token = tokens.tokenFor("company-demo", "company-demo");
        String csv = "Nr,Vorname,Nachname,Strasse,PLZ,Ort,Land,Steuerland,Steuerart,Steuernummer,Provision\n"
                + "P-9321,Anna,Berger,Weg 1,4020,Linz,Österreich,AT,VAT_ID,ATU45678931,100\n"
                + "P-9322,Max,Muster,Weg 2,4020,Linz,Österreich,AT,VAT_ID,ATU45678932,150\n"
                + "P-9323,Eva,Huber,Weg 3,4020,Linz,Österreich,AT,VAT_ID,ATU45678933,1000\n";
        String mapping = "{\"partnerNumber\":\"Nr\",\"firstName\":\"Vorname\",\"lastName\":\"Nachname\","
                + ADDRESS_MAPPING + "," + TAX_MAPPING + ",\"commissionPercent\":\"Provision\"}";

        given().auth().oauth2(token)
                .multiPart("file", "partner.csv", csv.getBytes(StandardCharsets.UTF_8), "text/csv")
                .multiPart("mapping", mapping)
                .when().post("/api/company/import/partners/commit")
                .then().statusCode(200)
                .body("acceptedCount", is(1))
                .body("rows[0].accepted", is(true))
                .body("rows[1].errors[0]", is("Provision darf 100% nicht überschreiten."))
                .body("rows[2].errors[0]", is("Provision darf 100% nicht überschreiten."));
    }

    @Test
    void tooLongTitleIsARowErrorAndSiblingImports() {
        String token = tokens.tokenFor("company-demo", "company-demo");
        String csvText = "Nr,Titel,Vorname,Nachname,Strasse,PLZ,Ort,Land,Steuerland,Steuerart,Steuernummer,Provision\n"
                + "P-9311,Mag.,Ok,Zeile,Weg 1,4020,Linz,Österreich,AT,VAT_ID,ATU45678921,5\n"
                + "P-9312," + "T".repeat(51) + ",Zu,Lang,Weg 1,4020,Linz,Österreich,AT,VAT_ID,ATU45678922,5\n";
        String mapping = "{\"partnerNumber\":\"Nr\",\"titlePrefix\":\"Titel\",\"firstName\":\"Vorname\","
                + "\"lastName\":\"Nachname\"," + ADDRESS_MAPPING + "," + TAX_MAPPING + ",\"commissionPercent\":\"Provision\"}";
        given().auth().oauth2(token)
                .multiPart("file", "partner.csv", csvText.getBytes(StandardCharsets.UTF_8), "text/csv")
                .multiPart("mapping", mapping)
                .when().post("/api/company/import/partners/commit")
                .then().statusCode(200)
                .body("acceptedCount", is(1))
                .body("rows[1].errors[0]", is("Titel vorne darf höchstens 50 Zeichen lang sein."));
    }
}
