package at.papo.partnerportal.export;

import at.papo.partnerportal.commission.CommissionMovement;
import at.papo.partnerportal.commission.CommissionRecord;
import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.OrderConfirmations;
import at.papo.partnerportal.support.TestCustomers;
import at.papo.partnerportal.support.TestCompanies;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import jakarta.inject.Inject;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;

@QuarkusTest
class CsvExportResourceTest {

    @Inject
    KeycloakTestTokens tokens;

    @Test
    void ordersExportHasHeaderRowUmlautRoundTripAndOneRowPerOrder() {
        String partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
        String companyToken = tokens.tokenFor("company-demo", "company-demo");
        long productId = Product.<Product>find("name", "Bohrmaschine Profi 750W").firstResult().id;

        given().auth().oauth2(partnerToken).contentType("application/json")
                .body(OrderConfirmations.confirm(partnerToken, "{\"kundeId\":" + TestCustomers.confirmed("PARTNER-DEMO", "Müller") + ","
                        + "\"items\":[{\"productId\":" + productId + ",\"quantity\":1}]}"))
                .when().post("/api/partner/orders")
                .then().statusCode(200);

        byte[] csv = given().auth().oauth2(companyToken)
                .when().get("/api/company/orders/export")
                .then().statusCode(200)
                .contentType("text/csv;charset=UTF-8")
                .extract().asByteArray();

        List<String> lines = decodeCsvLines(csv);
        assertEquals("\"Datum\";\"Partner\";\"Kunde\";\"Wert brutto\";\"Netto\";\"USt\";\"Provision %\";"
                + "\"Provision\";\"Provisionsstatus\";\"Status\";\"Art\";\"Eigenrabatt\"", lines.get(0));
        // company-demo exports only company 1 orders (add-company-tenancy).
        assertEquals(Order.count("partner.company", TestCompanies.one()) + 1, lines.size());

        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
        String mullerLine = lines.stream().filter(line -> line.contains("Müller")).findFirst()
                .orElseThrow(() -> new AssertionError("erwartete Umlaut-Zeile (Müller) nicht in Export gefunden"));
        // German-locale Excel: decimal comma, dd.MM.yyyy - not the raw dot-decimal/ISO form.
        assertEquals("\"" + today + "\";\"Huemer GmbH\";\"Jürgen Müller\";\"89,90\";\"74,92\";\"14,98\";\"\";\"0,00\";\"vorläufig\";\"Eingereicht\";\"Kundenbestellung\";\"\"",
                mullerLine);
    }

    // data-export spec: rows come from movements and legacy records, not from orders.
    @Test
    void commissionsExportHasOneRowPerMovementAndLegacyRecord() {
        String companyToken = tokens.tokenFor("company-demo", "company-demo");

        byte[] csv = given().auth().oauth2(companyToken)
                .when().get("/api/company/commissions/export")
                .then().statusCode(200)
                .contentType("text/csv;charset=UTF-8")
                .extract().asByteArray();

        List<String> lines = decodeCsvLines(csv);
        assertEquals("\"Datum\";\"Partner\";\"Bestell-Nr\";\"Art\";\"PP\";\"QP\";\"Satz %\";\"Basiswert\";"
                + "\"Provision\";\"Status\";\"Grund\"", lines.get(0));
        // One row per legacy record and per partner movement; pool bookings stay out.
        assertEquals(CommissionRecord.count("partner.company", TestCompanies.one())
                + CommissionMovement.count("company = ?1 and account = ?2", TestCompanies.one(),
                        CommissionMovement.Account.PARTNER) + 1, lines.size());
    }

    @Test
    void partnerCannotExportOrdersOrCommissions() {
        String partnerToken = tokens.tokenFor("partner-demo", "partner-demo");

        given().auth().oauth2(partnerToken)
                .when().get("/api/company/orders/export")
                .then().statusCode(403);
        given().auth().oauth2(partnerToken)
                .when().get("/api/company/commissions/export")
                .then().statusCode(403);
    }

    // Strips the UTF-8 BOM before decoding, mirroring how Excel/a real CSV reader would.
    private static List<String> decodeCsvLines(byte[] csv) {
        assertEquals((byte) 0xEF, csv[0]);
        assertEquals((byte) 0xBB, csv[1]);
        assertEquals((byte) 0xBF, csv[2]);
        String text = new String(csv, 3, csv.length - 3, StandardCharsets.UTF_8);
        return text.lines().toList();
    }
}
