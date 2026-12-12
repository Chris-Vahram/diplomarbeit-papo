package at.papo.partnerportal.mail;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.doi.LegalVersions;
import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.order.OrderOrigin;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.OrderConfirmations;
import at.papo.partnerportal.support.TestCompanies;
import at.papo.partnerportal.support.TestCustomers;
import io.quarkus.mailer.Mail;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// order-emails spec "Legal texts in the order confirmation" and "Confirmation note in the partner
// notice" (task 3.1). Base URL in tests: https://papo.test.
@QuarkusTest
class OrderEmailLegalTest {

    static final Pattern SPEC_REFERENCE = Pattern.compile("§|FR-\\d|BR-\\d|T-\\d|Pflichtenheft");

    @Inject
    KeycloakTestTokens tokens;

    @Inject
    MockMailbox mailbox;

    @Inject
    OrderEmailSender sender;

    String partnerToken;
    String companyToken;

    @BeforeEach
    void setUp() {
        partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
        companyToken = tokens.tokenFor("company-demo", "company-demo");
        sender.sendDue();
        mailbox.clear();
    }

    // The outbox sends at most 20 rows per run; rows of earlier test classes may still be waiting.
    private void sendUntilSent(long... orderIds) {
        for (int i = 0; i < 50; i++) {
            boolean pending = false;
            for (long id : orderIds) {
                pending |= OrderEmailTestSupport.rows(id).stream().anyMatch(r -> r.status == OutboxEmail.Status.PENDING);
            }
            if (!pending) {
                return;
            }
            sender.sendDue();
        }
    }

    private static String[] saved() {
        return QuarkusTransaction.requiringNew().call(() -> {
            CompanyProfile one = TestCompanies.one();
            return new String[] {one.legalAgb, one.legalWiderruf};
        });
    }

    private static void setTexts(String agb, String widerruf) {
        QuarkusTransaction.requiringNew().run(() -> {
            TestCompanies.one().legalAgb = agb;
            TestCompanies.one().legalWiderruf = widerruf;
        });
    }

    private static void assertNoSpecReferences(Mail mail) {
        assertFalse(SPEC_REFERENCE.matcher(mail.getText()).find(), mail.getText());
    }

    @Test
    void confirmationLinksTheVersionsStoredOnTheOrder() {
        String[] before = saved();
        String agb = "AGB zur Bestellung " + UUID.randomUUID();
        String later = "Spätere AGB " + UUID.randomUUID();
        try {
            setTexts(agb, null);
            long id = OrderEmailTestSupport.order(partnerToken, "Rechtstext", "rechtstext@example.at")
                    .then().statusCode(200).extract().jsonPath().getLong("id");
            // The company changes its AGB before the confirmation is sent.
            setTexts(later, null);
            sendUntilSent(id);

            Mail customer = mailbox.getMailsSentTo("rechtstext@example.at").get(0);
            String text = customer.getText();
            assertTrue(text.contains("Rechtstexte zu Ihrer Bestellung"), text);
            assertTrue(text.contains("https://papo.test/rechtstexte/agb/" + LegalVersions.of(agb)), text);
            assertFalse(text.contains(LegalVersions.of(later)), text);
            assertTrue(text.contains("https://papo.test/rechtstexte/widerruf/" + LegalVersions.PLACEHOLDER), text);
            assertTrue(text.contains(LegalVersions.PLACEHOLDER_NOTICE), text);
            assertNoSpecReferences(customer);
        } finally {
            setTexts(before[0], before[1]);
        }
    }

    @Test
    void partnerNoticeNamesTheConfirmationTime() {
        long ownId = OrderEmailTestSupport.order(partnerToken, "Partnerhinweis", null)
                .then().statusCode(200).extract().jsonPath().getLong("id");
        long byCompanyId = given().auth().oauth2(companyToken).contentType("application/json")
                .body(OrderConfirmations.confirm(companyToken, "{\"partnerId\":" + OrderEmailTestSupport.partnerDemoId()
                        + ",\"kundeId\":" + TestCustomers.confirmed("PARTNER-DEMO", "Firmenhinweis") + ","
                        + "\"items\":[{\"productId\":" + OrderEmailTestSupport.productId() + ",\"quantity\":1}]}"))
                .when().post("/api/company/orders").then().statusCode(200).extract().jsonPath().getLong("id");
        sendUntilSent(ownId, byCompanyId);

        List<Mail> notices = mailbox.getMailsSentTo("partner-demo@example.at");
        Mail own = notices.stream().filter(m -> m.getSubject().contains("Partnerhinweis")).findFirst().orElseThrow();
        assertTrue(Pattern.compile("Sie haben am \\d{2}\\.\\d{2}\\.\\d{4} um \\d{2}:\\d{2} bestätigt, dass Sie im Auftrag "
                        + "des Endkunden bestellen und dieser über Widerrufsbelehrung und AGB informiert wurde\\.")
                .matcher(own.getText()).find(), own.getText());
        Mail byCompany = notices.stream().filter(m -> m.getSubject().contains("Firmenhinweis")).findFirst().orElseThrow();
        String company = QuarkusTransaction.requiringNew().call(() -> TestCompanies.one().businessName);
        assertTrue(Pattern.compile("Die Bestellung wurde von " + Pattern.quote(company) + " in Ihrem Namen erfasst und am "
                        + "\\d{2}\\.\\d{2}\\.\\d{4} um \\d{2}:\\d{2} bestätigt\\.")
                .matcher(byCompany.getText()).find(), byCompany.getText());
        notices.forEach(OrderEmailLegalTest::assertNoSpecReferences);
    }

    // Shop orders have no confirmation record but carry their versions (rendered without the outbox).
    @Test
    void shopConfirmationLinksItsVersions() {
        Mail mail = QuarkusTransaction.requiringNew().call(() -> {
            Order order = new Order();
            order.id = 4711L;
            order.partner = Partner.find("partnerNumber", "PARTNER-DEMO").firstResult();
            order.kunde = new Kunde();
            order.kunde.lastName = "Shopkunde";
            order.origin = OrderOrigin.SHOP;
            order.termsVersion = "abcdef012345";
            order.withdrawalVersion = "0123456789ab";
            OrderEmail email = new OrderEmail();
            email.order = order;
            email.type = OrderEmail.Type.ORDER_CONFIRMATION;
            email.recipientRole = OrderEmail.RecipientRole.CUSTOMER;
            return OrderEmailContent.build(email, "shop@example.at", false, "https://papo.test");
        });
        assertTrue(mail.getText().contains("https://papo.test/rechtstexte/agb/abcdef012345"), mail.getText());
        assertTrue(mail.getText().contains("https://papo.test/rechtstexte/widerruf/0123456789ab"), mail.getText());
        assertFalse(mail.getText().contains("Platzhalter"), mail.getText());
    }
}
