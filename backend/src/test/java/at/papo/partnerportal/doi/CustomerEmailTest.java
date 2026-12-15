package at.papo.partnerportal.doi;

import at.papo.partnerportal.mail.CustomerEmail;
import at.papo.partnerportal.mail.CustomerEmail.Type;
import at.papo.partnerportal.mail.CustomerEmailSender;
import at.papo.partnerportal.mail.OutboxEmail.Status;
import at.papo.partnerportal.support.KeycloakTestTokens;
import io.quarkus.mailer.Mail;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static at.papo.partnerportal.doi.DoiTestSupport.ADDRESS;
import static at.papo.partnerportal.doi.DoiTestSupport.captureLogs;
import static at.papo.partnerportal.doi.DoiTestSupport.createId;
import static at.papo.partnerportal.doi.DoiTestSupport.kunde;
import static at.papo.partnerportal.doi.DoiTestSupport.mails;
import static at.papo.partnerportal.doi.DoiTestSupport.pendingLink;
import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// customer-double-opt-in spec "DOI confirmation e-mail" and "Partner notice on customer creation"
// (task 3.1). Redirect mode: OrderEmailRedirectTest.
@QuarkusTest
class CustomerEmailTest {

    @Inject
    KeycloakTestTokens tokens;

    @Inject
    MockMailbox mailbox;

    @Inject
    CustomerEmailSender sender;

    String token;

    @BeforeEach
    void setUp() {
        token = tokens.tokenFor("partner-demo", "partner-demo");
        sender.sendDue(); // flush rows queued by other test classes
        mailbox.clear();
    }

    @Test
    void creationQueuesAndSendsDoiMailAndPartnerNotice() {
        long id = createId(token, "Größbacher", "doi-anna@example.at");
        List<CustomerEmail> queued = mails(id);
        assertEquals(List.of(Type.DOI_REQUEST, Type.PARTNER_CUSTOMER_RECORDED), queued.stream().map(m -> m.type).toList());
        assertTrue(queued.stream().allMatch(m -> m.status == Status.PENDING));
        String link = pendingLink(id);
        assertNotNull(link);

        List<String> logs = captureLogs(sender::sendDue);
        assertTrue(logs.stream().noneMatch(l -> l.contains("@") || l.contains(link) || l.contains("Größbacher")
                || l.contains("Hauptstraße")), "no addresses, tokens or names in logs: " + logs);

        String deadline = DateTimeFormatter.ofPattern("dd.MM.yyyy").withZone(ZoneId.of("Europe/Vienna"))
                .format(kunde(id).doiDeadline);
        Mail doi = mailbox.getMailsSentTo("doi-anna@example.at").get(0);
        assertTrue(doi.getSubject().contains("Registrierung"), doi.getSubject());
        String text = doi.getText();
        assertTrue(text.contains("Jürgen Größbacher"), text);
        assertTrue(text.contains("Huemer GmbH"), "partner named: " + text);
        assertTrue(text.contains("Datenschutzhinweis"), text);
        assertTrue(text.contains("Datenschutzerklärung"), text);
        assertTrue(text.contains("https://papo.test/bestaetigen#" + link), text);
        assertTrue(text.contains(deadline), text);
        String finalDeletion = DateTimeFormatter.ofPattern("dd.MM.yyyy").withZone(ZoneId.of("Europe/Vienna"))
                .format(kunde(id).doiDeadline.plus(CustomerDoiService.REMINDER_WINDOW)
                        .plus(CustomerDoiService.REMINDER_VALIDITY));
        assertTrue(text.contains("spätestens am " + finalDeletion), "deletion date named: " + text);
        String html = doi.getHtml();
        assertNotNull(html, "DOI mail has an HTML part");
        assertTrue(html.contains("href=\"https://papo.test/bestaetigen#" + link + "\""), "confirmation button");
        assertTrue(html.contains(">Registrierung bestätigen</a>"), html);
        assertTrue(html.contains("Jürgen Größbacher"), html);

        Mail notice = mailbox.getMailsSentTo("partner-demo@example.at").get(0);
        assertTrue(notice.getText().contains("Jürgen Größbacher"));
        assertTrue(notice.getText().contains("erst möglich, nachdem der Endkunde den Link"), notice.getText());

        List<CustomerEmail> sent = mails(id);
        assertTrue(sent.stream().allMatch(m -> m.status == Status.SENT && m.linkToken == null));
        assertTrue(sent.stream().allMatch(m -> m.recipientAddress.contains("***")), "address masked after sending");
    }

    @Test
    void newLinkSupersedesUnsentOlderLink() {
        long id = createId(token, "Neue Adresse", "vorher@example.at");
        given().auth().oauth2(token).contentType("application/json")
                .body("{\"lastName\":\"Neue Adresse\",\"email\":\"nachher@example.at\","
                        + at.papo.partnerportal.support.CustomerJson.MASTER + "\"address\":" + ADDRESS + "}")
                .when().put("/api/partner/customers/" + id)
                .then().statusCode(200);

        List<CustomerEmail> rows = mails(id);
        CustomerEmail old = rows.get(0);
        assertEquals(Type.DOI_REQUEST, old.type);
        assertEquals(Status.SKIPPED, old.status);
        assertEquals("SUPERSEDED", old.skipReason);
        assertNull(old.linkToken);
        assertNull(old.recipientAddress);

        sender.sendDue();
        assertTrue(mailbox.getMailsSentTo("vorher@example.at").isEmpty());
        assertEquals(1, mailbox.getMailsSentTo("nachher@example.at").size());
    }
}
