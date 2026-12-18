package at.papo.partnerportal.importer;

import at.papo.partnerportal.support.KeycloakTestTokens;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.Response;
import org.junit.jupiter.api.Test;

import jakarta.inject.Inject;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class ProductImportResourceTest {

    @Inject
    KeycloakTestTokens tokens;

    private static final String MAPPING =
            "{\"articleNumber\":\"Nr\",\"name\":\"Artikel\",\"price\":\"Preis\",\"productGroup\":\"Gruppe\"}";

    private io.restassured.response.ValidatableResponse commit(String token, String csv, String mapping, String priceType) {
        var request = given().auth().oauth2(token)
                .multiPart("file", "products.csv", csv.getBytes(StandardCharsets.UTF_8), "text/csv")
                .multiPart("mapping", mapping);
        if (priceType != null) {
            request = request.multiPart("priceType", priceType);
        }
        return request.when().post("/api/company/import/products/commit").then();
    }

    @Test
    void commitParsesGermanDecimalPriceAndRejectsExistingNumber() {
        String token = companyToken();
        // Row 2 uses the number of a seeded demo article.
        String csv = "Nr;Artikel;Preis;Gruppe\nIMP-1;Importtestartikel;19,90;A\n001001;Bohrmaschine neu;50;A\n";

        commit(token, csv, MAPPING, "NET").statusCode(200)
                .body("totalRows", is(2))
                .body("acceptedCount", is(1))
                .body("rows[1].errors[0]", is("Artikelnummer bereits vorhanden"));

        given().auth().oauth2(token).when().get("/api/company/products").then().statusCode(200)
                .body("find { it.articleNumber == 'IMP-1' }.netPrice", is(19.9f))
                .body("find { it.articleNumber == '001001' }.name", is("Bohrmaschine Profi 750W"));
    }

    @Test
    void netPriceColumnIsConvertedAndInvalidTaxRateIsReported() {
        String token = companyToken();
        String csv = "Nr;Artikel;Netto;USt;Gruppe\nIMP-N1;Import Netto Standard;10,00;;A\nIMP-N2;Import Netto Buch;10;10 %;A\n"
                + "IMP-N3;Import Netto Falsch;10;19;A\n";

        commit(token, csv, "{\"articleNumber\":\"Nr\",\"name\":\"Artikel\",\"price\":\"Netto\",\"taxRate\":\"USt\","
                + "\"productGroup\":\"Gruppe\"}", "NET").statusCode(200)
                .body("acceptedCount", is(2))
                .body("rows[2].accepted", is(false))
                .body("rows[2].errors[0]", is("Steuersatz \"19\" ist ungültig (erlaubt: 20, 13, 10 oder 0 %)."));

        given().auth().oauth2(token).when().get("/api/company/products").then().statusCode(200)
                .body("find { it.articleNumber == 'IMP-N1' }.price", is(12.00f))
                .body("find { it.articleNumber == 'IMP-N1' }.taxRatePercent", is(20.0f))
                .body("find { it.articleNumber == 'IMP-N2' }.price", is(11.00f))
                .body("find { it.articleNumber == 'IMP-N2' }.taxRatePercent", is(10.0f));
    }

    @Test
    void grossPriceIsKeptExactlyAndPriceTypeIsRequired() {
        String token = companyToken();
        String csv = "Nr;Artikel;Preis;USt;Gruppe\nIMP-G1;Import Brutto Ermäßigt;11,30;13;A\nIMP-G2;Import Brutto krumm;12,99;20;A\n";
        String mapping = "{\"articleNumber\":\"Nr\",\"name\":\"Artikel\",\"price\":\"Preis\",\"taxRate\":\"USt\","
                + "\"productGroup\":\"Gruppe\"}";

        commit(token, csv, mapping, "BRUTTO").statusCode(400);
        commit(token, csv, mapping, null).statusCode(400)
                .body("message", is("Bitte angeben, ob die Preise netto oder brutto sind."));
        commit(token, csv.replace("Preis;", "Preis brutto;"), mapping.replace("Preis", "Preis brutto"), "NET")
                .statusCode(400).body("message", is("Die Preisspalte ist als Bruttopreis bezeichnet. Bitte „Bruttopreise“ wählen."));
        commit(token, "Nr;Artikel;Preis;Preis DE brutto;Gruppe\nIMP-NG2;DE Bruttopreis;10;12;A\n",
                "{\"articleNumber\":\"Nr\",\"name\":\"Artikel\",\"price\":\"Preis\",\"priceDe\":\"Preis DE brutto\","
                        + "\"productGroup\":\"Gruppe\"}", "NET").statusCode(400)
                .body("message", is("Die Preisspalte ist als Bruttopreis bezeichnet. Bitte „Bruttopreise“ wählen."));
        commit(token, csv, mapping, "GROSS").statusCode(200).body("acceptedCount", is(2));

        given().auth().oauth2(token).when().get("/api/company/products").then().statusCode(200)
                .body("find { it.articleNumber == 'IMP-G1' }.price", is(11.30f))
                .body("find { it.articleNumber == 'IMP-G1' }.netPrice", is(10.0f))
                .body("find { it.articleNumber == 'IMP-G2' }.price", is(12.99f))
                .body("find { it.articleNumber == 'IMP-G2' }.netPrice", is(10.825f));
    }

    @Test
    void articleNumberIsTheIdentity() {
        String token = companyToken();
        String csv = "Nr;Artikel;Preis;Gruppe\n"
                + "IMP-AB-10;Schutzhelm;1;A\n"        // row 2
                + "imp-ab-10;Schutzhelm Kopie;1;A\n"  // row 3: duplicate of row 2, case-insensitive
                + ";Ohne Nummer;1;A\n"                // row 4
                + "PAPO-5;Reserviert;1;A\n"           // row 5
                + "IMP-AB-11;Schutzhelm;1;A\n"        // row 6: same name, other number
                + "IMP-AB-12;Ohne Gruppe;1;\n";       // row 7
        commit(token, csv, MAPPING, "NET").statusCode(200)
                .body("acceptedCount", is(2))
                .body("rows[1].errors[0]", is("Doppelter Eintrag innerhalb der Datei (wie Zeile 2)."))
                .body("rows[2].errors[0]", is("Artikelnummer fehlt"))
                .body("rows[3].errors[0]", is("Das Präfix PAPO- ist für vorläufige Nummern reserviert."))
                .body("rows[4].accepted", is(true))
                .body("rows[5].errors[0]", is("Bitte eine Produktgruppe von A bis E wählen."));
    }

    @Test
    void xlsxTextCellKeepsLeadingZeros() throws Exception {
        String token = companyToken();
        byte[] xlsx;
        try (org.apache.poi.xssf.usermodel.XSSFWorkbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {
            var sheet = workbook.createSheet("Artikel");
            String[] header = { "Nr", "Artikel", "Preis", "Gruppe" };
            var headerRow = sheet.createRow(0);
            for (int i = 0; i < header.length; i++) {
                headerRow.createCell(i).setCellValue(header[i]);
            }
            var row = sheet.createRow(1);
            row.createCell(0).setCellValue("000777");
            row.createCell(1).setCellValue("Import XLSX Null");
            row.createCell(2).setCellValue(5.0);
            row.createCell(3).setCellValue("C");
            var out = new java.io.ByteArrayOutputStream();
            workbook.write(out);
            xlsx = out.toByteArray();
        }
        given().auth().oauth2(token)
                .multiPart("file", "products.xlsx", xlsx,
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                .multiPart("mapping", MAPPING).multiPart("priceType", "NET")
                .when().post("/api/company/import/products/commit")
                .then().statusCode(200).body("acceptedCount", is(1));
        given().auth().oauth2(token).when().get("/api/company/products").then().statusCode(200)
                .body("find { it.name == 'Import XLSX Null' }.articleNumber", is("000777"))
                .body("find { it.name == 'Import XLSX Null' }.productGroup", is("C"));
    }

    @Test
    void germanZonePointsAndFachbereichAreImported() {
        String token = companyToken();
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"code\":\"imp\",\"name\":\"Import Fachbereich\"}")
                .when().post("/api/company/specialist-areas").then().statusCode(200);
        // ZWI exists only in the second company.
        given().auth().oauth2(tokens.tokenFor("company-zwei", "company-zwei")).contentType("application/json")
                .body("{\"code\":\"ZWI\",\"name\":\"Nur Zwei\"}")
                .when().post("/api/company/specialist-areas").then().statusCode(200);
        String csv = "Nr;Artikel;Preis;Gruppe;Preis DE;USt DE;PP;QP;Fachbereich\n"
                + "IMP-DE1;Import DE;10;B;9,50;19;4,5;3;imp\n"
                + "IMP-DE2;Import DE halb;10;B;9,50;;;;\n"
                + "IMP-DE3;Import fremd;10;B;;;;;ZWI\n"
                + "IMP-DE4;Import negativ;10;B;;;-1;;\n";
        String mapping = "{\"articleNumber\":\"Nr\",\"name\":\"Artikel\",\"price\":\"Preis\",\"productGroup\":\"Gruppe\","
                + "\"priceDe\":\"Preis DE\",\"taxRateDe\":\"USt DE\",\"pp\":\"PP\",\"qp\":\"QP\","
                + "\"specialistArea\":\"Fachbereich\"}";
        commit(token, csv, mapping, "NET").statusCode(200)
                .body("acceptedCount", is(1))
                .body("rows[1].errors[0]", is("Für Deutschland bitte Nettopreis und Steuersatz angeben."))
                .body("rows[2].errors[0]", is("Fachbereich \"ZWI\" ist unbekannt oder deaktiviert."))
                .body("rows[3].errors[0]", is("PP und QP dürfen nicht negativ sein."));
        given().auth().oauth2(token).when().get("/api/company/products").then().statusCode(200)
                .body("find { it.articleNumber == 'IMP-DE1' }.netPriceDe", is(9.5f))
                .body("find { it.articleNumber == 'IMP-DE1' }.taxRateDe", is(19.0f))
                .body("find { it.articleNumber == 'IMP-DE1' }.pp", is(4.5f))
                .body("find { it.articleNumber == 'IMP-DE1' }.qp", is(3.0f))
                .body("find { it.articleNumber == 'IMP-DE1' }.specialistAreaCode", is("IMP"))
                .body("find { it.articleNumber == 'IMP-DE1' }.qualifiesOwnership", org.hamcrest.Matchers.nullValue())
                .body("find { it.articleNumber == 'IMP-DE1' }.requiresInstruction", org.hamcrest.Matchers.nullValue());
    }

    @Test
    void trainingClassificationColumnsAreOptionalIndependentAndValidated() {
        String token = companyToken();
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"code\":\"FLAGSIMP\",\"name\":\"Import Einstufung\"}")
                .post("/api/company/specialist-areas").then().statusCode(200);
        given().auth().oauth2(tokens.tokenFor("company-zwei", "company-zwei")).contentType("application/json")
                .body("{\"code\":\"FLAGFREMD\",\"name\":\"Fremde Einstufung\"}")
                .post("/api/company/specialist-areas").then().statusCode(200);
        int inactive = given().auth().oauth2(token).contentType("application/json")
                .body("{\"code\":\"FLAGSALT\",\"name\":\"Inaktive Einstufung\"}")
                .post("/api/company/specialist-areas").then().statusCode(200).extract().path("id");
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"code\":\"FLAGSALT\",\"name\":\"Inaktive Einstufung\",\"active\":false}")
                .put("/api/company/specialist-areas/" + inactive).then().statusCode(200);
        String csv = "Nr;Artikel;Preis;Gruppe;FB;Besitz;Einschulung\n"
                + "FLAG-1;A;10;A;FLAGSIMP;ja;Nein\n"
                + "FLAG-2;B;10;A;;Nein;Ja\n"
                + "FLAG-3;C;10;A;;Offen;\n"
                + "FLAG-4;D;10;A;;Ja;Nein\n"
                + "FLAG-5;E;10;A;FLAGFREMD;Ja;Ja\n"
                + "FLAG-6;F;10;A;FLAGSIMP;Vielleicht;Ja\n"
                + "FLAG-7;G;10;A;FLAGSIMP;Ja;true\n"
                + "FLAG-8;H;10;A;FLAGSALT;Ja;Nein\n";
        String mapping = "{\"articleNumber\":\"Nr\",\"name\":\"Artikel\",\"price\":\"Preis\",\"productGroup\":\"Gruppe\","
                + "\"specialistArea\":\"FB\",\"qualifiesOwnership\":\"Besitz\",\"requiresInstruction\":\"Einschulung\"}";
        commit(token, csv, mapping, "NET").statusCode(200).body("acceptedCount", is(3))
                .body("rows[3].errors[0]", is("Qualifizierende Ware braucht einen Fachbereich."))
                .body("rows[4].errors[0]", is("Fachbereich \"FLAGFREMD\" ist unbekannt oder deaktiviert."))
                .body("rows[5].errors[0]", is("Besitz qualifiziert: Bitte Offen, Ja oder Nein wählen."))
                .body("rows[6].errors[0]", is("Einschulung erforderlich: Bitte Offen, Ja oder Nein wählen."))
                .body("rows[7].errors[0]", is("Fachbereich \"FLAGSALT\" ist unbekannt oder deaktiviert."));
        given().auth().oauth2(token).get("/api/company/products").then().statusCode(200)
                .body("find { it.articleNumber == 'FLAG-1' }.qualifiesOwnership", is(true))
                .body("find { it.articleNumber == 'FLAG-1' }.requiresInstruction", is(false))
                .body("find { it.articleNumber == 'FLAG-2' }.qualifiesOwnership", is(false))
                .body("find { it.articleNumber == 'FLAG-2' }.requiresInstruction", is(true))
                .body("find { it.articleNumber == 'FLAG-3' }.qualifiesOwnership", org.hamcrest.Matchers.nullValue())
                .body("find { it.articleNumber == 'FLAG-3' }.requiresInstruction", org.hamcrest.Matchers.nullValue())
                .body("findAll { it.articleNumber?.startsWith('FLAG-') }.size()", is(3));
    }

    @Test
    void oversizedRowIsRejectedAndSiblingImported() {
        String csv = "Nr;Artikel;Preis;Gruppe;PP\n"
                + "IMP-OK;Import normal;5;A;1\n"
                + "IMP-BIG;Import zu teuer;90000000;A;\n"
                + "IMP-BIGPP;Import zu viele Punkte;5;A;100000000\n";
        commit(companyToken(), csv, "{\"articleNumber\":\"Nr\",\"name\":\"Artikel\",\"price\":\"Preis\","
                + "\"productGroup\":\"Gruppe\",\"pp\":\"PP\"}", "NET").statusCode(200)
                .body("acceptedCount", is(1))
                .body("rows[1].errors[0]", is("Preis: Wert ist zu groß (höchstens 99.999.999,99)."))
                .body("rows[2].errors[0]", is("PP: Wert ist zu groß (höchstens 99.999.999,99)."));
    }

    @Test
    void exponentAndRoundingBoundaryAreRowErrors() {
        String csv = "Nr;Artikel;Preis;Gruppe\n"
                + "IMP-EXP-OK;Import Grenze gültig;5;A\n"
                + "IMP-EXP;Import Exponent;1e999999;A\n"
                + "IMP-EDGE;Import Rundungsgrenze;83333333,32915;A\n";
        // As gross, 83333333.32915 is a valid price (net 69444444.4410); only the exponent row fails.
        commit(companyToken(), csv, MAPPING, "GROSS").statusCode(200)
                .body("acceptedCount", is(2))
                .body("rows[1].errors[0]", is("Preis ist keine gültige Zahl."));
        commit(companyToken(), "Nr;Artikel;Preis;Gruppe\nIMP-EDGE2;Import Rundungsgrenze;83333333,32915;A\n",
                MAPPING, "NET").statusCode(200)
                .body("acceptedCount", is(0))
                .body("rows[0].errors[0]", is("Preis: Wert ist zu groß (höchstens 99.999.999,99)."));
    }

    @Test
    void concurrentImportsWithOverlappingNumberCreateItOnce() throws Exception {
        String token = companyToken();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Response> first = executor.submit(() -> {
                start.await();
                return commit(token, "Nr;Artikel;Preis;Gruppe\nIMP-PAR;Parallel gemeinsam;1;A\nIMP-PAR-1;Parallel eins;1;A\n",
                        MAPPING, "NET").extract().response();
            });
            Future<Response> second = executor.submit(() -> {
                start.await();
                return commit(token, "Nr;Artikel;Preis;Gruppe\nIMP-PAR;Parallel gemeinsam;1;A\nIMP-PAR-2;Parallel zwei;1;A\n",
                        MAPPING, "NET").extract().response();
            });
            start.countDown();
            Response a = first.get(20, TimeUnit.SECONDS);
            Response b = second.get(20, TimeUnit.SECONDS);
            assertTrue(a.statusCode() == 200 && b.statusCode() == 200);
            assertTrue(a.path("acceptedCount").equals(2) ^ b.path("acceptedCount").equals(2));
        } finally {
            executor.shutdownNow();
        }
        given().auth().oauth2(token).when().get("/api/company/products").then().statusCode(200)
                .body("findAll { it.articleNumber == 'IMP-PAR' }.size()", is(1))
                .body("findAll { it.articleNumber == 'IMP-PAR-1' || it.articleNumber == 'IMP-PAR-2' }.size()", is(2));
    }

    @Test
    void previewSuggestsMappingForUmlautHeader() {
        String token = tokens.tokenFor("company-demo", "company-demo");
        // "Verfügbar" must transliterate to "verfuegbar" and match the available field's alias.
        byte[] csv = "Nr;Artikel;Preis;Verfügbar\nIMP-V;Testartikel;9,99;ja\n".getBytes(StandardCharsets.UTF_8);

        given().auth().oauth2(token)
                .multiPart("file", "products.csv", csv, "text/csv")
                .when().post("/api/company/import/products/preview")
                .then().statusCode(200)
                .body("suggestedMapping.available", is("Verfügbar"));
    }

    @Test
    void commitAcceptsKnownAndBlankCategoriesButRejectsUnknownAndInactiveRows() {
        String token = companyToken();
        int activeId = createCategory(token, "Import aktive Kategorie");
        int inactiveId = createCategory(token, "Import inaktive Kategorie");
        deactivateCategory(token, inactiveId, "Import inaktive Kategorie");
        String csv = "Nr;Artikel;Preis;Gruppe;Kategorie\n"
                + "IMP-K1;Import Kategorie aktiv;1,00;A;Import aktive Kategorie\n"
                + "IMP-K2;Import Kategorie leer;2,00;A;\n"
                + "IMP-K3;Import Kategorie unbekannt;3,00;A;Import unbekannte Kategorie\n"
                + "IMP-K4;Import Kategorie inaktiv;4,00;A;Import inaktive Kategorie\n";

        commit(token, csv, CATEGORY_MAPPING, "NET").statusCode(200)
                .body("totalRows", is(4))
                .body("acceptedCount", is(2))
                .body("rejectedCount", is(2))
                .body("rows[2].errors[0]", is("Artikelkategorie ist unbekannt."))
                .body("rows[3].errors[0]", is("Artikelkategorie ist deaktiviert."));

        given().auth().oauth2(token).when().get("/api/company/products")
                .then().statusCode(200)
                .body("find { it.name == 'Import Kategorie aktiv' }.categoryId", is(activeId))
                .body("find { it.name == 'Import Kategorie leer' }.categoryId", is((Object) null));

        given().auth().oauth2(token).when().get("/api/company/categories")
                .then().statusCode(200)
                .body("find { it.name == 'Import unbekannte Kategorie' }", is((Object) null));
    }

    @Test
    void commitUsesCurrentCategoryAfterPreviewRenameAndDeactivate() {
        String token = companyToken();
        int renamedId = createCategory(token, "Import Vorschau alt");
        preview(token, "Import Vorschau alt", "Import Vorschau Rename Artikel");
        updateCategory(token, renamedId, "Import Vorschau neu", true);
        commitSingleCategoryRow(token, "Import Vorschau Rename Artikel", "Import Vorschau alt")
                .statusCode(200).body("acceptedCount", is(0)).body("rejectedCount", is(1));

        int deactivatedId = createCategory(token, "Import Vorschau deaktivieren");
        preview(token, "Import Vorschau deaktivieren", "Import Vorschau Deactivate Artikel");
        deactivateCategory(token, deactivatedId, "Import Vorschau deaktivieren");
        commitSingleCategoryRow(token, "Import Vorschau Deactivate Artikel", "Import Vorschau deaktivieren")
                .statusCode(200).body("acceptedCount", is(0)).body("rejectedCount", is(1));
    }

    @Test
    void failedPersistRollsBackEarlierAcceptedProducts() {
        String token = companyToken();
        // A name longer than its column passes validation but fails on persist.
        String csv = "Nr;Artikel;Preis;Gruppe\n"
                + "IMP-R1;Import Rollback zuerst;1,00;A\n"
                + "IMP-R2;" + "x".repeat(300) + ";1,00;A\n";

        commit(token, csv, MAPPING, "NET").statusCode(500);

        given().auth().oauth2(token).when().get("/api/company/products")
                .then().statusCode(200)
                .body("find { it.name == 'Import Rollback zuerst' }", is((Object) null));
    }

    @Test
    void parallelCommitsWithSameCategoryFinishWithoutDeadlock() throws Exception {
        String token = companyToken();
        createCategory(token, "Import Parallel Kategorie");
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Response> first = executor.submit(() -> commitSingleCategoryRowAfterStart(token,
                    "Import parallel eins", start));
            Future<Response> second = executor.submit(() -> commitSingleCategoryRowAfterStart(token,
                    "Import parallel zwei", start));
            start.countDown();
            assertTrue(first.get(10, TimeUnit.SECONDS).statusCode() == 200);
            assertTrue(second.get(10, TimeUnit.SECONDS).statusCode() == 200);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void oversizedImportIsRejectedBeforeParsingForPreviewAndCommit() {
        String token = companyToken();
        byte[] tooLarge = new byte[2 * 1024 * 1024 + 1];

        given().auth().oauth2(token)
                .multiPart("file", "products.csv", tooLarge, "text/csv")
                .when().post("/api/company/import/products/preview")
                .then().statusCode(413);

        given().auth().oauth2(token)
                .multiPart("file", "products.csv", tooLarge, "text/csv")
                .multiPart("mapping", "{}")
                .when().post("/api/company/import/products/commit")
                .then().statusCode(413);
    }

    private String companyToken() {
        return tokens.tokenFor("company-demo", "company-demo");
    }

    private int createCategory(String token, String name) {
        return given().auth().oauth2(token).contentType("application/json")
                .body("{\"name\":\"" + name + "\"}")
                .when().post("/api/company/categories").then().statusCode(200).extract().path("id");
    }

    private void updateCategory(String token, int id, String name, boolean active) {
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"name\":\"" + name + "\",\"active\":" + active + "}")
                .when().put("/api/company/categories/" + id).then().statusCode(200);
    }

    private void deactivateCategory(String token, int id, String name) {
        updateCategory(token, id, name, false);
    }

    private void preview(String token, String category, String productName) {
        String csv = "Nr;Artikel;Preis;Gruppe;Kategorie\n" + number(productName) + ";" + productName + ";1,00;A;" + category + "\n";
        given().auth().oauth2(token)
                .multiPart("file", "products.csv", csv.getBytes(StandardCharsets.UTF_8), "text/csv")
                .when().post("/api/company/import/products/preview").then().statusCode(200);
    }

    private io.restassured.response.ValidatableResponse commitSingleCategoryRow(String token, String productName,
            String category) {
        String csv = "Nr;Artikel;Preis;Gruppe;Kategorie\n" + number(productName) + ";" + productName + ";1,00;A;" + category + "\n";
        return commit(token, csv, CATEGORY_MAPPING, "NET");
    }

    private Response commitSingleCategoryRowAfterStart(String token, String productName, CountDownLatch start)
            throws InterruptedException {
        start.await();
        return commitSingleCategoryRow(token, productName, "Import Parallel Kategorie").extract().response();
    }

    private static final String CATEGORY_MAPPING = "{\"articleNumber\":\"Nr\",\"name\":\"Artikel\",\"price\":\"Preis\","
            + "\"productGroup\":\"Gruppe\",\"category\":\"Kategorie\"}";

    private static String number(String name) {
        String number = "IMP-" + name.replaceAll("[^A-Za-z0-9]", "-");
        return number.length() > 30 ? number.substring(0, 30) : number;
    }
}
