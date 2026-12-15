package at.papo.partnerportal.doi;

import at.papo.partnerportal.customer.DoiStatus;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.mail.CustomerEmail;
import at.papo.partnerportal.mail.CustomerEmail.Type;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.TestCustomers;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusMock;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static at.papo.partnerportal.doi.DoiTestSupport.ADDRESS;
import static at.papo.partnerportal.doi.DoiTestSupport.createId;
import static at.papo.partnerportal.doi.DoiTestSupport.kunde;
import static at.papo.partnerportal.doi.DoiTestSupport.mails;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// customer-double-opt-in spec "Expiry with partial deletion", "One reminder after expiry",
// "Final deletion" and "E-mail change restarts DOI" (task 6.1), with a movable DOI clock.
@QuarkusTest
class CustomerDoiLifecycleTest {

    static class MovableClock extends DoiClock {
        Instant now = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MILLIS);

        @Override
        public Instant now() {
            return now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }
    }

    @Inject
    KeycloakTestTokens tokens;

    @Inject
    CustomerDoiJob job;

    MovableClock clock;
    String token;

    @BeforeEach
    void setUp() {
        clock = new MovableClock();
        QuarkusMock.installMockForType(clock, DoiClock.class);
        token = tokens.tokenFor("partner-demo", "partner-demo");
    }

    private io.restassured.response.Response reminder(long id) {
        return given().auth().oauth2(token).when().post("/api/partner/customers/" + id + "/reminder");
    }

    private io.restassured.response.Response update(long id, String email) {
        return given().auth().oauth2(token).contentType("application/json")
                .body("{\"lastName\":\"Geändert\"," + at.papo.partnerportal.support.CustomerJson.MASTER
                        + "\"email\":\"" + email + "\",\"address\":"
                        + ADDRESS + "}")
                .when().put("/api/partner/customers/" + id);
    }

    private long expiredCustomer(String lastName, String email) {
        long id = createId(token, lastName, email);
        clock.advance(Duration.ofDays(14).plusMinutes(1));
        job.run();
        return id;
    }

    @Test
    void deadlinePassesAndOnlyNameAndEmailRemain() {
        long id = createId(token, "Fristablauf", "frist@example.at");
        QuarkusTransaction.requiringNew().run(() -> {
            Kunde created = Kunde.findById(id);
            created.customerType = at.papo.partnerportal.customer.CustomerType.FIRMA;
            created.companyName = "Frist GmbH";
            created.deliveryAddress = new at.papo.partnerportal.common.Address("Lieferweg 1", "4600", "Wels", "AT");
        });
        clock.advance(Duration.ofDays(13));
        job.run();
        assertEquals(DoiStatus.OFFEN, kunde(id).doiStatus);

        clock.advance(Duration.ofDays(1).plusMinutes(1));
        job.run();

        Kunde kunde = kunde(id);
        assertEquals(DoiStatus.ABGELAUFEN, kunde.doiStatus);
        assertEquals("Fristablauf", kunde.lastName);
        assertEquals("Jürgen", kunde.firstName);
        assertEquals("frist@example.at", kunde.email);
        assertNull(kunde.address);
        assertNull(kunde.phone);
        assertNull(kunde.salutation);
        assertNull(kunde.language);
        assertNull(kunde.deliveryAddress);
        assertEquals(at.papo.partnerportal.customer.CustomerType.FIRMA, kunde.customerType);
        assertEquals("Frist GmbH", kunde.companyName);
        assertEquals(clock.now, kunde.doiExpiredAt);
        QuarkusTransaction.requiringNew().run(() -> {
            assertEquals(0, CustomerDoiToken.count("kunde.id = ?1 and usedAt is null", id));
            CustomerDeletionLog entry = CustomerDeletionLog.find("kundeId", id).firstResult();
            assertEquals(CustomerDeletionLog.Step.PARTIAL, entry.step);
            assertEquals(DoiStatus.OFFEN, entry.previousStatus);
        });
        given().auth().oauth2(token).when().get("/api/partner/customers").then().statusCode(200)
                .body("find { it.id == " + id + " }.doiStatus", is("ABGELAUFEN"))
                .body("find { it.id == " + id + " }.displayName", is("Frist GmbH"))
                .body("find { it.id == " + id + " }.reminderPossibleUntil", is(
                        clock.now.plus(Duration.ofDays(7)).toString()));
    }

    @Test
    void expiredCustomerCannotBeEdited() {
        long id = expiredCustomer("Gesperrt", "gesperrt@example.at");
        update(id, "gesperrt@example.at").then().statusCode(409);
        assertEquals("Gesperrt", kunde(id).lastName);
    }

    @Test
    void exactlyOneReminderWithSevenDayLink() {
        long open = createId(token, "Noch offen", "noch-offen@example.at");
        reminder(open).then().statusCode(409);

        long id = expiredCustomer("Erinnerung", "erinnerung@example.at");
        reminder(id).then().statusCode(200)
                .body("doiReminderSentAt", is(clock.now.toString()))
                .body("reminderPossibleUntil", is((Object) null));

        QuarkusTransaction.requiringNew().run(() -> {
            CustomerDoiToken link = CustomerDoiToken.find("kunde.id = ?1 and usedAt is null", id).firstResult();
            assertEquals(CustomerDoiToken.Kind.REMINDER, link.kind);
            assertEquals(clock.now.plus(Duration.ofDays(7)), link.expiresAt);
        });
        assertTrue(mails(id).stream().anyMatch(m -> m.type == Type.DOI_REMINDER && m.linkToken != null));

        reminder(id).then().statusCode(409);
        reminder(999_999_999L).then().statusCode(404);
    }

    @Test
    void unansweredReminderDeletesCustomerButKeepsAuthorization() {
        long id = expiredCustomer("Reminder verfällt", "verfaellt@example.at");
        reminder(id).then().statusCode(200);
        clock.advance(Duration.ofDays(6));
        job.run();
        assertNotNull(kunde(id));

        clock.advance(Duration.ofDays(1).plusMinutes(1));
        job.run();

        assertFinalDeletion(id);
    }

    @Test
    void customerWithoutReminderIsDeletedAfterSevenDays() {
        long id = expiredCustomer("Ohne Reminder", "ohne-reminder@example.at");
        clock.advance(Duration.ofDays(7).plusMinutes(1));
        job.run();

        assertFinalDeletion(id);
    }

    private void assertFinalDeletion(long id) {
        assertNull(kunde(id));
        QuarkusTransaction.requiringNew().run(() -> {
            assertEquals(0, CustomerDoiToken.count("kunde.id", id));
            assertEquals(0, CustomerEmail.count("kunde.id", id));
            CustomerDeletionLog entry = CustomerDeletionLog.find("kundeId = ?1 and step = ?2", id,
                    CustomerDeletionLog.Step.FINAL).firstResult();
            assertEquals(DoiStatus.ABGELAUFEN, entry.previousStatus);
            assertNotNull(entry.partnerId);
            assertEquals(1, CustomerAuthorization.count("kundeId", id));
        });
        given().auth().oauth2(token).when().get("/api/partner/customers").then().statusCode(200)
                .body("find { it.id == " + id + " }", is((Object) null));
    }

    @Test
    void emailChangeRestartsDoiForConfirmedAndLegacyCustomers() {
        long confirmed = TestCustomers.confirmed("PARTNER-DEMO", "Bestätigt Wechsel", "wechsel-alt@example.at");
        long legacy = TestCustomers.confirmed("PARTNER-DEMO", "Legacy Wechsel", null);
        QuarkusTransaction.requiringNew().run(() -> Kunde.<Kunde>findById(legacy).doiLegacy = true);

        for (long id : new long[] {confirmed, legacy}) {
            update(id, "wechsel-neu-" + id + "@example.at").then().statusCode(200)
                    .body("doiStatus", is("OFFEN"))
                    .body("doiLegacy", is(false));
            Kunde kunde = kunde(id);
            assertEquals(clock.now.plus(Duration.ofDays(14)), kunde.doiDeadline);
            List<Type> types = mails(id).stream().map(m -> m.type).toList();
            assertEquals(List.of(Type.DOI_REQUEST, Type.PARTNER_CUSTOMER_RECORDED), types);
            QuarkusTransaction.requiringNew().run(() ->
                    assertEquals(1, CustomerDoiToken.count("kunde.id = ?1 and usedAt is null", id)));
        }
    }

    @Test
    void unchangedEmailKeepsStatus() {
        long id = TestCustomers.confirmed("PARTNER-DEMO", "Gleiche Adresse", "gleich@example.at");
        update(id, "Gleich@example.at").then().statusCode(200).body("doiStatus", is("BESTAETIGT"));
        assertTrue(mails(id).isEmpty());
        assertFalse(kunde(id).doiLegacy);
    }

    @Test
    void foreignCustomerIsNotFound() {
        long foreign = TestCustomers.withStatus("P-1002", "Fremd DOI", "fremd@example.at", DoiStatus.ABGELAUFEN);
        reminder(foreign).then().statusCode(404);
        update(foreign, "uebernahme@example.at").then().statusCode(404);
        assertEquals("fremd@example.at", kunde(foreign).email);
    }
}
