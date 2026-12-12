package at.papo.partnerportal.order;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.commission.CommissionRecord;
import at.papo.partnerportal.doi.LegalVersions;
import at.papo.partnerportal.legal.OrderConfirmation;
import at.papo.partnerportal.mail.OrderEmail;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.seed.DemoDataSeeder;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.OrderConfirmations;
import at.papo.partnerportal.support.TestCompanies;
import at.papo.partnerportal.support.TestCustomers;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// order-legal-confirmation spec, server side (task 2.1).
@QuarkusTest
class OrderConfirmationTest {

    static final String INCOMPLETE = "Bitte alle drei Bestätigungen setzen.";
    static final String CHANGED = "Die Rechtstexte wurden geändert, bitte neu bestätigen.";

    @Inject
    KeycloakTestTokens tokens;

    String partnerToken;
    String companyToken;

    @BeforeEach
    void setUp() {
        partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
        companyToken = tokens.tokenFor("company-demo", "company-demo");
    }

    static long productId(String name) {
        return QuarkusTransaction.requiringNew().call(() -> Product.<Product>find("name", name).firstResult().id);
    }

    static long partnerDemoId() {
        return QuarkusTransaction.requiringNew().call(
                () -> Partner.<Partner>find("partnerNumber", "PARTNER-DEMO").firstResult().id);
    }

    static String partnerBody(long kundeId, long productId, String confirmation) {
        return "{\"kundeId\":" + kundeId + ",\"items\":[{\"productId\":" + productId + ",\"quantity\":1}]"
                + (confirmation == null ? "" : ",\"confirmation\":" + confirmation) + "}";
    }

    static String companyBody(long kundeId, long productId, String confirmation) {
        return "{\"partnerId\":" + partnerDemoId() + "," + partnerBody(kundeId, productId, confirmation).substring(1);
    }

    // Nothing of an order exists for the customer: no order, commission, mail or record.
    static void assertNothingStored(long kundeId) {
        QuarkusTransaction.requiringNew().run(() -> {
            assertEquals(0, Order.count("kunde.id", kundeId));
            assertEquals(0, CommissionRecord.count("order.kunde.id", kundeId));
            assertEquals(0, OrderEmail.count("order.kunde.id", kundeId));
            assertEquals(0, OrderConfirmation.count("kundeId", kundeId));
        });
    }

    private String versions(boolean foreign, boolean withdrawal, boolean terms) {
        String full = OrderConfirmations.json(partnerToken);
        return full.replace("\"foreignAddress\":true", "\"foreignAddress\":" + foreign)
                .replace("\"withdrawal\":true", "\"withdrawal\":" + withdrawal)
                .replace("\"terms\":true", "\"terms\":" + terms);
    }

    @Test
    void missingOrIncompleteConfirmationIsRejectedAndStoresNothing() {
        long kundeId = TestCustomers.confirmed("PARTNER-DEMO", "Unbestätigt-" + UUID.randomUUID());
        long product = productId("Akkuschrauber 18V Set");

        for (String confirmation : new String[] {null, versions(true, true, false), versions(false, true, true),
                versions(true, false, true)}) {
            given().auth().oauth2(partnerToken).contentType("application/json")
                    .body(partnerBody(kundeId, product, confirmation))
                    .when().post("/api/partner/orders")
                    .then().statusCode(400).body("message", is(INCOMPLETE));
            given().auth().oauth2(companyToken).contentType("application/json")
                    .body(companyBody(kundeId, product, confirmation))
                    .when().post("/api/company/orders")
                    .then().statusCode(400).body("message", is(INCOMPLETE));
        }
        assertNothingStored(kundeId);
    }

    @Test
    void outdatedLegalTextVersionIsRejectedWith409() {
        long kundeId = TestCustomers.confirmed("PARTNER-DEMO", "Veraltet-" + UUID.randomUUID());
        long product = productId("Akkuschrauber 18V Set");
        String current = OrderConfirmations.json(partnerToken);
        String oldTerms = current.replaceFirst("\"termsVersion\":\"[^\"]*\"", "\"termsVersion\":\"000000000000\"");
        String oldWithdrawal = current.replaceFirst("\"withdrawalVersion\":\"[^\"]*\"", "\"withdrawalVersion\":\"000000000000\"");

        for (String confirmation : List.of(oldTerms, oldWithdrawal)) {
            given().auth().oauth2(partnerToken).contentType("application/json")
                    .body(partnerBody(kundeId, product, confirmation))
                    .when().post("/api/partner/orders")
                    .then().statusCode(409).body("message", is(CHANGED));
            given().auth().oauth2(companyToken).contentType("application/json")
                    .body(companyBody(kundeId, product, confirmation))
                    .when().post("/api/company/orders")
                    .then().statusCode(409).body("message", is(CHANGED));
        }
        assertNothingStored(kundeId);
    }

    @Test
    void partnerOrderStoresExactlyOneRecord() {
        String[] saved = savedTexts();
        String agb = "AGB für Bestätigung " + UUID.randomUUID();
        try {
            QuarkusTransaction.requiringNew().run(() -> {
                TestCompanies.one().legalAgb = agb;
                TestCompanies.one().legalWiderruf = null;
            });
            long kundeId = TestCustomers.confirmed("PARTNER-DEMO", "Bestätigt-" + UUID.randomUUID());
            long orderId = given().auth().oauth2(partnerToken).contentType("application/json")
                    .body(partnerBody(kundeId, productId("Akkuschrauber 18V Set"), OrderConfirmations.json(partnerToken)))
                    .when().post("/api/partner/orders")
                    .then().statusCode(200).extract().jsonPath().getLong("id");

            QuarkusTransaction.requiringNew().run(() -> {
                List<OrderConfirmation> records = OrderConfirmation.list("orderId", orderId);
                assertEquals(1, records.size());
                OrderConfirmation record = records.get(0);
                assertEquals(OrderConfirmation.ActorRole.PARTNER, record.actorRole);
                assertEquals(DemoDataSeeder.PARTNER_DEMO_SUBJECT, record.loginSubject);
                assertEquals(partnerDemoId(), record.partnerId);
                assertEquals(kundeId, record.kundeId);
                assertEquals(TestCompanies.one().id, record.companyId);
                assertTrue(record.foreignAddressConfirmed && record.withdrawalConfirmed && record.termsConfirmed);
                assertEquals(LegalVersions.ORDER_NOTICE_TEXT_VERSION, record.noticeTextVersion);
                assertEquals(LegalVersions.of(agb), record.termsVersion);
                // No Widerrufsbelehrung maintained: placeholder version, the order is still possible.
                assertEquals(LegalVersions.PLACEHOLDER, record.withdrawalVersion);
                assertTrue(record.confirmedAt != null);

                Order order = Order.findById(orderId);
                assertEquals(LegalVersions.of(agb), order.termsVersion);
                assertEquals(LegalVersions.PLACEHOLDER, order.withdrawalVersion);
            });
        } finally {
            restore(saved);
        }
    }

    @Test
    void companyOrderRecordsTheCompanyLogin() {
        long kundeId = TestCustomers.confirmed("PARTNER-DEMO", "Firma-" + UUID.randomUUID());
        long orderId = given().auth().oauth2(companyToken).contentType("application/json")
                .body(companyBody(kundeId, productId("Akkuschrauber 18V Set"), OrderConfirmations.json(companyToken)))
                .when().post("/api/company/orders")
                .then().statusCode(200).extract().jsonPath().getLong("id");

        QuarkusTransaction.requiringNew().run(() -> {
            OrderConfirmation record = OrderConfirmation.find("orderId", orderId).firstResult();
            assertEquals(OrderConfirmation.ActorRole.COMPANY, record.actorRole);
            assertEquals(DemoDataSeeder.COMPANY_DEMO_SUBJECT, record.loginSubject);
        });
    }

    @Test
    void failedOrderAfterValidConfirmationLeavesNoRecord() {
        long kundeId = TestCustomers.confirmed("PARTNER-DEMO", "Gescheitert-" + UUID.randomUUID());
        given().auth().oauth2(partnerToken).contentType("application/json")
                .body(partnerBody(kundeId, 999_999L, OrderConfirmations.json(partnerToken)))
                .when().post("/api/partner/orders")
                .then().statusCode(404);
        assertNothingStored(kundeId);
    }

    private static String[] savedTexts() {
        return QuarkusTransaction.requiringNew().call(() -> {
            CompanyProfile one = TestCompanies.one();
            return new String[] {one.legalAgb, one.legalWiderruf};
        });
    }

    private static void restore(String[] texts) {
        QuarkusTransaction.requiringNew().run(() -> {
            TestCompanies.one().legalAgb = texts[0];
            TestCompanies.one().legalWiderruf = texts[1];
        });
    }
}
