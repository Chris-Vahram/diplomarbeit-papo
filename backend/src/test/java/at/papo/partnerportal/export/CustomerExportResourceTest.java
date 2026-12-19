package at.papo.partnerportal.export;

import at.papo.partnerportal.business.CompanyLogin;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.customer.CustomerLanguage;
import at.papo.partnerportal.customer.CustomerType;
import at.papo.partnerportal.customer.DoiStatus;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.customer.KundeOrigin;
import at.papo.partnerportal.partner.Salutation;
import at.papo.partnerportal.seed.DemoDataSeeder;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.TestCustomers;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.inject.Inject;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.List;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class CustomerExportResourceTest {
    @Inject KeycloakTestTokens tokens;

    @Test
    void exportsOnlyDistinctEligibleRequestedCustomersAsTextAndEmptyListHasHeaders() throws Exception {
        String company = tokens.tokenFor("company-demo", "company-demo");
        long eligible = TestCustomers.confirmed("PARTNER-DEMO", "=Formel", "zero@example.at");
        long shop = TestCustomers.confirmed("PARTNER-DEMO", "Shop");
        long foreign = TestCustomers.confirmed("Z-0001", "Foreign");
        long pending = TestCustomers.withStatus("PARTNER-DEMO", "Pending", "pending@example.at",
                DoiStatus.OFFEN);
        long expired = TestCustomers.withStatus("PARTNER-DEMO", "Expired", "expired@example.at",
                DoiStatus.ABGELAUFEN);
        long legacy = TestCustomers.confirmed("P-1003", "Legacy");
        QuarkusTransaction.requiringNew().run(() -> {
            Kunde k = Kunde.findById(legacy);
            k.doiLegacy = true;
            k.createdAt = null;
            k.phone = null;
            k.deliveryAddress = null;
            assertFalse(k.ownerPartner.active);
            Kunde full = Kunde.findById(eligible);
            full.customerType = CustomerType.FIRMA;
            full.companyName = "@Firma";
            full.phone = "+43 123456";
            full.salutation = Salutation.DIVERS;
            full.language = CustomerLanguage.EN;
            full.deliveryAddress = new Address("-Straße 1", "01067", "Dresden", "DE");
            full.createdAt = Instant.parse("2026-01-01T23:30:00Z");
        });
        QuarkusTransaction.requiringNew().run(() -> Kunde.<Kunde>findById(shop).origin = KundeOrigin.SHOP);
        byte[] file = given().auth().oauth2(company).contentType("application/json")
                .header("X-Company-Id", "999999").header("X-Forwarded-Host", "other.invalid")
                .body(new CustomerExportRequest(List.of(eligible, eligible, shop, foreign, pending, expired, legacy, Long.MAX_VALUE)))
                .post("/api/company/customers/export").then().statusCode(200)
                .header("Content-Disposition", org.hamcrest.Matchers.containsString("PAPO-Endkunden.xlsx"))
                .header("Cache-Control", org.hamcrest.Matchers.is("no-store")).extract().asByteArray();
        try (var workbook = WorkbookFactory.create(new ByteArrayInputStream(file))) {
            var sheet = workbook.getSheet("Daten");
            assertNotNull(sheet);
            assertEquals(3, sheet.getPhysicalNumberOfRows());
            var headers = List.of("Partnernummer", "Kundentyp", "Firmenname", "Anrede", "Vorname", "Nachname",
                    "E-Mail", "Telefon", "Rechnungsstraße und Hausnummer", "Rechnungs-PLZ", "Rechnungsort",
                    "Rechnungsland", "Lieferstraße und Hausnummer", "Liefer-PLZ", "Lieferort", "Lieferland",
                    "Sprache", "Anlagedatum", "DOI-Status", "Herkunft");
            assertEquals("Legacy", sheet.getRow(1).getCell(5).getStringCellValue());
            assertNull(sheet.getRow(1).getCell(7));
            assertNull(sheet.getRow(1).getCell(17));
            assertEquals(1, workbook.getNumberOfSheets());
            var expected = List.of("PARTNER-DEMO", "Firma", "@Firma", "Divers", "Jürgen", "=Formel",
                    "zero@example.at", "+43 123456", "Teststr. 1", "4020", "Linz", "AT",
                    "-Straße 1", "01067", "Dresden", "DE", "EN", "02.01.2026", "Bestätigt", "Portal");
            assertEquals(expected.size(), sheet.getRow(0).getLastCellNum());
            assertEquals(expected.size(), sheet.getRow(2).getLastCellNum());
            for (int i = 0; i < expected.size(); i++) {
                assertEquals(headers.get(i), sheet.getRow(0).getCell(i).getStringCellValue());
                var cell = sheet.getRow(2).getCell(i);
                assertEquals(org.apache.poi.ss.usermodel.CellType.STRING, cell.getCellType());
                assertEquals(expected.get(i), cell.getStringCellValue());
            }
        }
        byte[] empty = given().auth().oauth2(company).contentType("application/json").body("{\"customerIds\":[]}")
                .post("/api/company/customers/export").then().statusCode(200).extract().asByteArray();
        try (var workbook = WorkbookFactory.create(new ByteArrayInputStream(empty))) {
            assertEquals(1, workbook.getSheet("Daten").getPhysicalNumberOfRows());
        }
    }

    @Test
    void exportRequiresCompanyAndSelection() {
        given().contentType("application/json").body("{\"customerIds\":[]}").post("/api/company/customers/export").then().statusCode(401);
        given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo")).contentType("application/json")
                .body("{\"customerIds\":[]}").post("/api/company/customers/export").then().statusCode(403);
        given().auth().oauth2(tokens.tokenFor("company-demo", "company-demo")).contentType("application/json")
                .body("{}").post("/api/company/customers/export").then().statusCode(400);
        given().auth().oauth2(tokens.tokenFor("company-demo", "company-demo")).contentType("application/json")
                .body("{\"customerIds\":[0]}").post("/api/company/customers/export").then().statusCode(400);
    }

    @Test
    void rejectsIdsThatWouldOtherwiseBeCoercedToAnotherCustomer() {
        String company = tokens.tokenFor("company-demo", "company-demo");
        for (String invalid : List.of("1.99", "\"2\"", "null", "-1", "true")) {
            given().auth().oauth2(company).contentType("application/json")
                    .body("{\"customerIds\":[" + invalid + "]}")
                    .post("/api/company/customers/export").then().statusCode(400);
        }
    }

    @Test
    void revokedCompanyBindingIsDenied() {
        String company = tokens.tokenFor("company-zwei", "company-zwei");
        QuarkusTransaction.requiringNew().run(() -> {
            CompanyLogin login = CompanyLogin.find("oidcSubject", DemoDataSeeder.COMPANY_ZWEI_SUBJECT).firstResult();
            login.revokedAt = Instant.now();
        });
        try {
            given().auth().oauth2(company).contentType("application/json").body("{\"customerIds\":[]}")
                    .post("/api/company/customers/export").then().statusCode(403);
        } finally {
            QuarkusTransaction.requiringNew().run(() -> {
                CompanyLogin login = CompanyLogin.find("oidcSubject", DemoDataSeeder.COMPANY_ZWEI_SUBJECT).firstResult();
                login.revokedAt = null;
            });
        }
    }
}
