package at.papo.partnerportal.shop;

import at.papo.partnerportal.business.BusinessTaxIdentifier;
import at.papo.partnerportal.business.BusinessTaxIdentifierType;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.mail.OutboxEmail;
import at.papo.partnerportal.mail.ShopReviewReminderEmail;
import at.papo.partnerportal.mail.ShopReviewReminderSender;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.TestCompanies;
import io.quarkus.mailer.Mail;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// shop-settings spec: settings page, review reminders, deadline and sending.
@QuarkusTest
class ShopReviewReminderTest {

    private static final String SETTINGS = "/api/company/shop-settings";

    @Inject
    KeycloakTestTokens tokens;

    @Inject
    ShopReviewReminderJob job;

    @Inject
    ShopReviewReminderSender sender;

    @Inject
    PartnerShopService shopService;

    @Inject
    MockMailbox mailbox;

    private String company() {
        return tokens.tokenFor("company-demo", "company-demo");
    }

    @AfterEach
    void switchRemindersOff() {
        save(true, 3, null, List.of());
    }

    private Map<String, Object> save(boolean enabled, int after, Integer repeat, List<String> recipients) {
        long revision = ((Number) given().auth().oauth2(company()).when().get(SETTINGS).then().statusCode(200)
                .extract().path("revision")).longValue();
        Map<String, Object> body = new HashMap<>();
        body.put("reminderEnabled", enabled);
        body.put("reminderAfterDays", after);
        body.put("reminderRepeatDays", repeat);
        body.put("recipients", recipients);
        body.put("revision", revision);
        return given().auth().oauth2(company()).contentType(ContentType.JSON).body(body).when().put(SETTINGS)
                .then().statusCode(200).extract().as(Map.class);
    }

    // Partner with an open submission first submitted at the given local time (Europe/Vienna).
    private String submittedPartner(LocalDateTime firstSubmitted) {
        String name = "Erinnerung " + UUID.randomUUID().toString().substring(0, 8);
        long partnerId = QuarkusTransaction.requiringNew().call(() -> {
            Partner partner = new Partner();
            partner.company = TestCompanies.one();
            partner.partnerNumber = "ERI-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            partner.companyName = name;
            partner.commissionPercent = new BigDecimal("10.00");
            partner.address = new Address("Teststraße 1", "4020", "Linz", "Österreich");
            partner.taxIdentifier = new BusinessTaxIdentifier("AT", BusinessTaxIdentifierType.VAT_ID, "ATU12345675");
            partner.persist();
            shopService.enableInTransaction(partner.id, null, "test");
            return partner.id;
        });
        TestShops.submit(partnerId);
        QuarkusTransaction.requiringNew().run(() -> {
            ShopReviewCycle cycle = ShopReviewCycle.openFor(PartnerShop.find("partner.id", partnerId).firstResult())
                    .orElseThrow();
            cycle.firstSubmittedAt = firstSubmitted.atZone(ShopReviewService.ZONE).toInstant();
        });
        return name;
    }

    private static ZonedDateTime at(int year, int month, int day, int hour) {
        return ZonedDateTime.of(year, month, day, hour, 0, 0, 0, ShopReviewService.ZONE);
    }

    private int remind(ZonedDateTime now) {
        return job.remind(now);
    }

    // Queued reminder rows listing this partner.
    private static List<ShopReviewReminderEmail> mailsFor(String partnerName) {
        return QuarkusTransaction.requiringNew().call(() -> ShopReviewReminderEmail
                .<ShopReviewReminderEmail>list("lines like ?1", "%" + partnerName + "%"));
    }

    @Test
    void holidayIsSkippedAndReminderComesOncePerDay() {
        String recipient = "pruefung-" + UUID.randomUUID().toString().substring(0, 8) + "@example.at";
        save(true, 3, null, List.of(recipient));
        String partner = submittedPartner(LocalDateTime.of(2026, 12, 23, 10, 0));

        remind(at(2026, 12, 28, 8));
        assertTrue(mailsFor(partner).isEmpty());
        assertEquals(0, remind(at(2026, 12, 29, 6)));
        assertTrue(mailsFor(partner).isEmpty());
        remind(at(2026, 12, 29, 8));
        List<ShopReviewReminderEmail> mails = mailsFor(partner);
        assertEquals(1, mails.size());
        assertEquals(recipient, mails.get(0).recipientAddress);
        assertTrue(mails.get(0).lines.contains(partner + "\tVollprüfung\t3"));

        // Second run the same morning and without repetition later: nothing new.
        remind(at(2026, 12, 29, 9));
        remind(at(2027, 1, 4, 8));
        assertEquals(1, mailsFor(partner).size());

        mailbox.clear();
        sender.sendDue();
        Mail mail = mailbox.getMailsSentTo(recipient).get(0);
        assertTrue(mail.getText().contains(partner + " – Vollprüfung – wartet seit 3 Arbeitstagen"), mail.getText());
        assertTrue(mail.getText().contains("https://papo.test/#/company/shop-reviews"));
        assertFalse(mail.getText().contains("Spec"));
        assertFalse(mail.getText().matches("(?s).*(FR-|BR-|§).*"));
    }

    @Test
    void repetitionListsTheReviewAgain() {
        String recipient = "wiederholung-" + UUID.randomUUID().toString().substring(0, 8) + "@example.at";
        save(true, 3, 2, List.of(recipient));
        String partner = submittedPartner(LocalDateTime.of(2027, 2, 1, 10, 0));
        remind(at(2027, 2, 4, 8));
        assertEquals(1, mailsFor(partner).size());
        remind(at(2027, 2, 5, 8));
        assertEquals(1, mailsFor(partner).size());
        remind(at(2027, 2, 8, 8));
        assertEquals(2, mailsFor(partner).size());
    }

    @Test
    void oneMailPerCompanyListsSeveralReviews() {
        String recipient = "sammel-" + UUID.randomUUID().toString().substring(0, 8) + "@example.at";
        save(true, 3, null, List.of(recipient));
        String first = submittedPartner(LocalDateTime.of(2027, 3, 1, 9, 0));
        String second = submittedPartner(LocalDateTime.of(2027, 3, 2, 9, 0));
        remind(at(2027, 3, 8, 8));
        List<ShopReviewReminderEmail> mails = mailsFor(first);
        assertEquals(1, mails.size());
        assertTrue(mails.get(0).lines.contains(second));
        assertEquals(OutboxEmail.Status.PENDING, mails.get(0).status);
    }

    @Test
    void noReminderWhenSwitchedOffOrWithoutAddress() {
        String partner = submittedPartner(LocalDateTime.of(2027, 4, 1, 9, 0));
        save(false, 1, null, List.of("aus-" + UUID.randomUUID().toString().substring(0, 8) + "@example.at"));
        remind(at(2027, 4, 9, 8));
        save(true, 1, null, List.of());
        remind(at(2027, 4, 12, 8));
        assertTrue(mailsFor(partner).isEmpty());
        given().auth().oauth2(company()).when().get(SETTINGS).then().statusCode(200)
                .body("reminderEnabled", is(true))
                .body("recipients.size()", is(0));
    }

    @Test
    void settingsAreCompanyOnlyValidatedAndAudited() {
        given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo")).when().get(SETTINGS)
                .then().statusCode(403);
        long revision = ((Number) given().auth().oauth2(company()).when().get(SETTINGS).then().statusCode(200)
                .extract().path("revision")).longValue();
        Map<String, Object> invalid = new HashMap<>(Map.of("reminderEnabled", true, "reminderAfterDays", 3,
                "recipients", List.of("buero(at)firma.at"), "revision", revision));
        given().auth().oauth2(company()).contentType(ContentType.JSON).body(invalid).when().put(SETTINGS)
                .then().statusCode(400).body("message", is("Bitte eine gültige E-Mail-Adresse eingeben."));
        invalid.put("recipients", List.of());
        invalid.put("reminderAfterDays", 21);
        given().auth().oauth2(company()).contentType(ContentType.JSON).body(invalid).when().put(SETTINGS)
                .then().statusCode(400);

        long changes = QuarkusTransaction.requiringNew().call(() -> ShopSettingsChange.count());
        Map<String, Object> saved = save(true, 5, 2, List.of("Buero@firma.at", "buero@firma.at"));
        assertEquals(List.of("Buero@firma.at"), saved.get("recipients"));
        assertEquals("company-demo", saved.get("updatedBy"));
        assertEquals(changes + 1, QuarkusTransaction.requiringNew().call(() -> ShopSettingsChange.count()));

        // Outdated revision.
        invalid.put("reminderAfterDays", 3);
        invalid.put("revision", revision);
        given().auth().oauth2(company()).contentType(ContentType.JSON).body(invalid).when().put(SETTINGS)
                .then().statusCode(409);

        // Company two keeps its own settings.
        given().auth().oauth2(tokens.tokenFor("company-zwei", "company-zwei")).when().get(SETTINGS)
                .then().statusCode(200).body("recipients.size()", is(0));
    }

    @Test
    void reviewViewHintsAtChangedSettings() {
        String partner = submittedPartner(LocalDateTime.of(2027, 5, 3, 9, 0));
        long reviewId = QuarkusTransaction.requiringNew().call(() -> ShopReviewCycle.<ShopReviewCycle>find(
                "closedAt is null and shop.partner.companyName = ?1", partner).firstResult().id);
        given().auth().oauth2(company()).when().get("/api/company/shop-reviews/" + reviewId)
                .then().statusCode(200).body("settingsChanged", is(false));
        save(true, 4, null, List.of());
        given().auth().oauth2(company()).when().get("/api/company/shop-reviews/" + reviewId)
                .then().statusCode(200).body("settingsChanged", is(true));
    }
}
