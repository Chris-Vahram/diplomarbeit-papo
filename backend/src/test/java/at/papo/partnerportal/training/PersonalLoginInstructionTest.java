package at.papo.partnerportal.training;

import at.papo.partnerportal.mail.InstructionEmailSender;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.partner.PartnerLogin;
import at.papo.partnerportal.seed.DemoDataSeeder;
import at.papo.partnerportal.support.LockWait;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Person of a confirmation (add-personal-partner-logins): partner-demo-eva is a personal login of the
// same partner as the shared partner-demo.
@QuarkusTest
class PersonalLoginInstructionTest extends PartnerCaseTestBase {

    private static final String EVA = "Eva Demo";

    @Inject InstructionEmailSender sender;
    @Inject MockMailbox mailbox;

    private String evaToken;

    @BeforeEach
    void loginAsEva() {
        evaToken = tokens.tokenFor("partner-demo-eva", "partner-demo-eva");
    }

    @AfterEach
    void restoreLogins() {
        login(DemoDataSeeder.PARTNER_DEMO_EVA_SUBJECT, EVA, null);
        login(DemoDataSeeder.PARTNER_DEMO_SUBJECT, null, null);
    }

    @Test
    void personalLoginStoresItsNameAndIsMarkedForCompanyAndPartner() {
        long id = assignedCase();
        QuarkusTransaction.requiringNew().run(() ->
                Kunde.<Kunde>findById(customerIds.getLast()).email = "person@example.test");
        long revision = acceptedRevision(id); // accepted by a colleague with the shared login
        mailbox.clear();
        view(evaToken, id).body("loginPersonName", equalTo(EVA));
        ValidatableResponse confirmed = confirm(evaToken, id, personal(revision, EVA), null).statusCode(200)
                .body("proof.performedBy", equalTo(EVA)).body("proof.personalLogin", equalTo(true));
        ValidatableResponse company = detail(id).body("proof.personalLogin", equalTo(true)).body("result.by", equalTo(EVA));
        for (ValidatableResponse response : new ValidatableResponse[] {confirmed, company}) {
            assertFalse(response.extract().asString().contains(DemoDataSeeder.PARTNER_DEMO_EVA_SUBJECT));
        }
        sender.sendDue();
        for (String address : new String[] {"firma@example.test", "person@example.test"}) {
            var mail = mailbox.getMailsSentTo(address).getLast();
            assertFalse((mail.getText() + mail.getHtml()).contains(DemoDataSeeder.PARTNER_DEMO_EVA_SUBJECT));
        }
        assertTrue(mailbox.getMailsSentTo("firma@example.test").getLast().getText().contains("Mit persönlichem Login bestätigt"));
        String customer = mailbox.getMailsSentTo("person@example.test").getLast().getText();
        assertTrue(customer.contains(EVA));
        assertFalse(customer.contains("Login") || customer.contains("nachgewiesen"));
    }

    @Test
    void sharedLoginKeepsTheTypedNameWithTheMarker() {
        long id = assignedCase();
        QuarkusTransaction.requiringNew().run(() ->
                Kunde.<Kunde>findById(customerIds.getLast()).email = "person@example.test");
        long revision = acceptedRevision(id);
        mailbox.clear();
        own(id).body("loginPersonName", nullValue());
        confirm(id, online(revision), null).statusCode(200).body("proof.personalLogin", equalTo(false));
        detail(id).body("proof.performedBy", equalTo("Eva Müller")).body("proof.personalLogin", equalTo(false));
        sender.sendDue();
        assertTrue(mailbox.getMailsSentTo("firma@example.test").getLast().getText().contains("Person nicht nachgewiesen"));
        assertFalse(mailbox.getMailsSentTo("person@example.test").getLast().getText().contains("nachgewiesen"));
        // Naming the login later neither changes the case nor its replay.
        login(DemoDataSeeder.PARTNER_DEMO_SUBJECT, "Anna", null);
        confirm(id, online(revision), null).statusCode(200).body("proof.personalLogin", equalTo(false));
    }

    @Test
    void formThatNoLongerMatchesTheLoginStoresNothing() {
        long id = assignedCase();
        long revision = acceptedRevision(id);
        confirm(evaToken, id, personal(revision, "Berta"), null).statusCode(409);
        confirm(evaToken, id, online(revision), null).statusCode(409); // typed in the form of a shared login
        confirm(id, personal(revision, EVA), null).statusCode(409); // the shared login is not Eva
        login(DemoDataSeeder.PARTNER_DEMO_EVA_SUBJECT, "Eva Maier", null);
        confirm(evaToken, id, personal(revision, EVA), null).statusCode(409);
        login(DemoDataSeeder.PARTNER_DEMO_EVA_SUBJECT, EVA, Instant.now());
        confirm(evaToken, id, personal(revision, EVA), null).statusCode(403);
        assertEquals(0L, QuarkusTransaction.requiringNew().call(() -> InstructionProof.count("instruction.id", id)));
        detail(id).body("row.status", equalTo("ZUGETEILT")).body("revision", equalTo((int) revision));
    }

    @Test
    void retryOfTheSamePersonSurvivesARenameAndAnotherPersonIsRejected() {
        long id = assignedCase();
        long revision = acceptedRevision(id);
        Map<String, String> form = personal(revision, EVA);
        confirm(evaToken, id, form, null).statusCode(200);
        login(DemoDataSeeder.PARTNER_DEMO_EVA_SUBJECT, "Eva Maier", null);
        confirm(evaToken, id, form, null).statusCode(200).body("proof.performedBy", equalTo(EVA));
        confirm(evaToken, id, personal(revision, "Eva Maier"), null).statusCode(200).body("proof.performedBy", equalTo(EVA));
        // A second person, even with the same name and the same entries.
        login(DemoDataSeeder.PARTNER_DEMO_SUBJECT, EVA, null);
        confirm(id, form, null).statusCode(409);
        form.put("note", "Anders");
        confirm(evaToken, id, form, null).statusCode(409);
    }

    @Test
    void typedConfirmationOfAColleagueIsNotTakenForAPersonalOne() {
        long id = assignedCase();
        long revision = acceptedRevision(id);
        Map<String, String> typed = online(revision);
        typed.put("performedBy", EVA);
        confirm(id, typed, null).statusCode(200);
        confirm(evaToken, id, personal(revision, EVA), null).statusCode(409);
        detail(id).body("proof.personalLogin", equalTo(false));
    }

    @Test
    void twoLoginsConfirmingAtTheSameTimeStoreOnePerson() throws Exception {
        long id = assignedCase();
        long revision = acceptedRevision(id);
        login(DemoDataSeeder.PARTNER_DEMO_SUBJECT, EVA, null); // same name, other person
        java.util.concurrent.CyclicBarrier barrier = new java.util.concurrent.CyclicBarrier(2);
        var calls = java.util.stream.Stream.of(evaToken, partnerToken).map(token -> CompletableFuture.supplyAsync(() -> {
            try {
                barrier.await();
            } catch (Exception exception) {
                throw new IllegalStateException(exception);
            }
            return confirm(token, id, personal(revision, EVA), null).extract().statusCode();
        })).toList();
        assertEquals(java.util.List.of(200, 409), calls.stream().map(CompletableFuture::join).sorted().toList());
        assertEquals(1L, QuarkusTransaction.requiringNew().call(() -> InstructionProof.count("instruction.id", id)));
    }

    @Test
    void olderConfirmationStaysUnverifiedEvenIfTheLoginIsPersonalNow() {
        long id = assignedCase();
        long revision = acceptedRevision(id);
        confirm(id, online(revision), null).statusCode(200);
        QuarkusTransaction.requiringNew().run(() -> Partner.getEntityManager().createNativeQuery(
                "update instruction_proof set personal_login = null, confirmed_by_subject = null where instruction_id = ?1")
                .setParameter(1, id).executeUpdate());
        login(DemoDataSeeder.PARTNER_DEMO_SUBJECT, "Eva Müller", null);
        own(id).body("proof.personalLogin", equalTo(false)).body("proof.performedBy", equalTo("Eva Müller"));
        detail(id).body("proof.personalLogin", equalTo(false));
        confirm(id, online(revision), null).statusCode(200);
    }

    // The request waits for the login row: a rename or removal in progress decides.
    @Test
    void changeInProgressIsSeenByAWaitingConfirmation() throws Exception {
        long id = assignedCase();
        long revision = acceptedRevision(id);
        for (boolean removal : new boolean[] {false, true}) {
            var waiting = QuarkusTransaction.requiringNew().call(() -> {
                PartnerLogin login = PartnerLogin.find("oidcSubject", DemoDataSeeder.PARTNER_DEMO_EVA_SUBJECT).firstResult();
                if (removal) login.revokedAt = Instant.now();
                else login.personName = "Eva Maier";
                PartnerLogin.flush();
                var running = CompletableFuture.supplyAsync(() ->
                        confirm(evaToken, id, personal(revision, EVA), null).extract().statusCode());
                LockWait.await();
                return running;
            });
            assertEquals(removal ? 403 : 409, waiting.join());
        }
        detail(id).body("row.status", equalTo("ZUGETEILT"));
    }

    private static Map<String, String> personal(long revision, String name) {
        Map<String, String> form = online(revision);
        form.put("performedBy", name);
        form.put("personalLogin", "true");
        return form;
    }

    private static ValidatableResponse view(String token, long id) {
        return given().auth().oauth2(token).get(PARTNER_PATH + "/" + id).then().statusCode(200);
    }

    private static void login(String subject, String personName, Instant revokedAt) {
        QuarkusTransaction.requiringNew().run(() -> PartnerLogin.update(
                "personName = ?1, revokedAt = ?2 where oidcSubject = ?3", personName, revokedAt, subject));
    }
}
