package at.papo.partnerportal.training;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.mail.InstructionEmail;
import at.papo.partnerportal.mail.InstructionEmail.RecipientRole;
import at.papo.partnerportal.mail.InstructionEmail.Type;
import at.papo.partnerportal.mail.InstructionEmailSender;
import at.papo.partnerportal.mail.MailTransport;
import at.papo.partnerportal.mail.OutboxEmail.Status;
import io.quarkus.mailer.Mail;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.runtime.LaunchMode;
import io.quarkus.test.junit.QuarkusMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import io.vertx.ext.mail.SMTPException;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.ConnectException;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Mails after confirmation and correction (customer-instruction spec, design D0).
@QuarkusTest
class InstructionEmailTest extends PartnerCaseTestBase {

    private static final String CUSTOMER = "einschulung@example.test";
    private static final String COMPANY = "firma@example.test";

    @Inject InstructionEmailSender sender;
    @Inject MockMailbox mailbox;

    @BeforeEach
    void contactData() {
        contact("kontakt@example.test", "+43 732 1000");
        mailbox.clear();
    }

    @AfterEach
    void resetContact() {
        contact(null, null);
    }

    @Test
    void customerGetsNoteAndPaperFormAndCompanyTheFactsOnly() {
        long id = assignedCase();
        email(CUSTOMER);
        Map<String, String> form = online(acceptedRevision(id));
        form.put("proofType", "PAPER");
        form.put("note", "Zeile <1>\r\nZeile 2");
        confirm(id, form, PDF).statusCode(200).body("emails", nullValue());
        confirm(id, form, PDF).statusCode(200);
        assertEquals(2, count(id));
        sender.sendDue();

        Mail customer = only(CUSTOMER);
        assertEquals("Ihre Einschulung zu Bestellung Nr. " + orderIds.getLast(), customer.getSubject());
        for (String part : List.of("Guten Tag Kundin Einschulung,", "hat uns gemeldet, dass Ihre Einschulung durchgeführt wurde",
                "Testgerät", "Eva Müller", "Zeile <1>\nZeile 2", "im Anhang", "kontakt@example.test", "+43 732 1000")) {
            assertTrue(customer.getText().contains(part), part + " in " + customer.getText());
        }
        assertTrue(customer.getHtml().contains("Zeile &lt;1&gt;<br>Zeile 2"));
        assertEquals(1, customer.getAttachments().size());
        assertEquals("application/pdf", customer.getAttachments().getFirst().getContentType());
        assertArrayEquals(PDF, bytes(customer));

        Mail company = only(COMPANY);
        assertTrue(company.getText().contains("Endkunde: Kundin Einschulung") && company.getText().contains("Zeile 2"));
        assertTrue(company.getAttachments().isEmpty());
        detail(id).body("emails.status", equalTo(List.of("SENT", "SENT")))
                .body("emails[0].maskedAddress", equalTo("e***@example.test"));

        contact("", "");
        Mail plain = correctedMail(id, null);
        assertFalse(plain.getText().contains("E-Mail:") || plain.getText().contains("Telefon:"));
    }

    @Test
    void correctionAfterSendingGoesOnceToTheCustomerWithTheReasonOnlyIfChosen() {
        long hidden = confirmed();
        sender.sendDue();
        Mail neutral = correctedMail(hidden, false);
        assertTrue(neutral.getText().contains("wurde korrigiert und gilt nicht mehr"));
        assertFalse(neutral.getText().contains("Interner Grund") || neutral.getHtml().contains("Interner Grund"));
        long before = detail(hidden).extract().jsonPath().getLong("revision");
        assertEquals(3, count(hidden));

        long shared = confirmed();
        sender.sendDue();
        long revision = revision(shared);
        mailbox.clear();
        correct(shared, revision, true).statusCode(200);
        correct(shared, revision, true).statusCode(200);
        correct(shared, revision, false).statusCode(409);
        sender.sendDue();
        assertTrue(only(CUSTOMER).getText().contains("Interner Grund"));
        assertEquals(0, mailbox.getMailsSentTo(COMPANY).size());
        assertEquals(3, count(shared));
        assertEquals(before, revision(hidden));
    }

    @Test
    void correctionBeforeSendingStopsBothMails() {
        long id = confirmed();
        correct(id, revision(id), true).statusCode(200);
        sender.sendDue();
        assertEquals(0, mailbox.getTotalMessagesSent());
        detail(id).body("emails.skipReason", equalTo(List.of("SUPERSEDED", "SUPERSEDED")));
        for (InstructionEmail email : rows(id)) retry(id, email.id).statusCode(409);
    }

    @Test
    void certainFailureNeedsNoCorrectionButAnUnclearOneDoes() {
        for (boolean unclear : new boolean[] {false, true}) {
            long id = confirmed();
            transport(unclear ? new RuntimeException(new java.util.concurrent.TimeoutException())
                    : new RuntimeException(new SMTPException("try again later", 451, List.of("451 4.7.1"), false)));
            sender.sendDue();
            correct(id, revision(id), false).statusCode(200);
            assertEquals(unclear ? 3 : 2, count(id));
            assertEquals("SUPERSEDED", row(id, Type.INSTRUCTION_CONFIRMED, RecipientRole.CUSTOMER).skipReason);
        }
    }

    @Test
    void sendThatFailsDuringTheCorrectionStopsBothMails() {
        long id = confirmed();
        long revision = revision(id);
        QuarkusMock.installMockForType(new MailTransport() {
            @Override
            public void send(Mail mail) {
                if (mail.getTo().contains(CUSTOMER)) {
                    correct(id, revision, false).statusCode(200); // the row is SENDING here
                }
                throw new RuntimeException(new ConnectException("Connection refused"));
            }
        }, MailTransport.class);
        sender.sendDue();
        assertEquals(Status.PENDING, row(id, Type.INSTRUCTION_CORRECTED, RecipientRole.CUSTOMER).status);
        makeDue(id);
        sender.sendDue();
        assertTrue(rows(id).stream().allMatch(e -> "SUPERSEDED".equals(e.skipReason)));
    }

    @Test
    void crashAfterHandoverStillSendsTheCorrection() {
        long id = confirmed();
        // As after a crash: claimed and handed over long ago, no result stored.
        QuarkusTransaction.requiringNew().run(() -> InstructionEmail.update("status = ?1, claimedAt = ?2, possibleDeliveries = 1 "
                + "where instruction.id = ?3", Status.SENDING, Instant.now().minusSeconds(3600), id));
        correct(id, revision(id), false).statusCode(200);
        sender.sendDue();
        assertEquals(1, mailbox.getTotalMessagesSent());
        assertTrue(only(CUSTOMER).getSubject().startsWith("Korrektur"));
        assertEquals("SUPERSEDED", row(id, Type.INSTRUCTION_CONFIRMED, RecipientRole.CUSTOMER).skipReason);
    }

    @Test
    void lastAttemptFailingAfterTheCorrectionCannotBeRetried() {
        long id = confirmed();
        correct(id, revision(id), false).statusCode(200);
        InstructionEmail first = row(id, Type.INSTRUCTION_CONFIRMED, RecipientRole.CUSTOMER);
        QuarkusTransaction.requiringNew().run(() ->
                InstructionEmail.update("status = ?1, skipReason = null where id = ?2", Status.FAILED, first.id));
        retry(id, first.id).statusCode(409);
    }

    @Test
    void failureIsVisibleAndCanBeRetriedOnce() {
        long id = confirmed();
        transport(new RuntimeException("message exceeds allowed size limit"));
        for (int attempt = 0; attempt < 5; attempt++) {
            makeDue(id);
            sender.sendDue();
        }
        detail(id).body("row.status", equalTo("NACHWEIS_VORHANDEN")).body("emails[0].status", equalTo("FAILED"))
                .body("emails[0].lastErrorCode", equalTo("TOO_LARGE"));
        InstructionEmail failed = row(id, Type.INSTRUCTION_CONFIRMED, RecipientRole.CUSTOMER);
        assertEquals(0, failed.possibleDeliveries);
        List<CompletableFuture<Integer>> retries = List.of(
                CompletableFuture.supplyAsync(() -> retry(id, failed.id).extract().statusCode()),
                CompletableFuture.supplyAsync(() -> retry(id, failed.id).extract().statusCode()));
        assertEquals(List.of(200, 409), retries.stream().map(CompletableFuture::join).sorted().toList());

        String path = PATH + "/" + id + "/emails/" + failed.id + "/retry";
        given().auth().oauth2(tokens.tokenFor("company-zwei", "company-zwei")).contentType("application/json")
                .post(path).then().statusCode(404);
        given().auth().oauth2(partnerToken).contentType("application/json").post(path).then().statusCode(403);
        long other = confirmed();
        retry(other, failed.id).statusCode(404);
    }

    @Test
    void missingAddressAndBrokenContentDoNotBlockAnything() {
        long id = assignedCase();
        email(null);
        confirm(id, online(acceptedRevision(id)), null).statusCode(200);
        InstructionEmail customer = row(id, Type.INSTRUCTION_CONFIRMED, RecipientRole.CUSTOMER);
        assertEquals("NO_RECIPIENT", customer.skipReason);
        retry(id, customer.id).statusCode(409);
        email(CUSTOMER);
        retry(id, customer.id).statusCode(200).body("emails[0].status", equalTo("PENDING"));

        // Without the proof the mail cannot be rendered; later rows are still sent.
        QuarkusTransaction.requiringNew().run(() -> InstructionProof.delete("instruction.id", id));
        long next = confirmed();
        mailbox.clear();
        sender.sendDue();
        InstructionEmail broken = row(id, Type.INSTRUCTION_CONFIRMED, RecipientRole.CUSTOMER);
        assertEquals(Status.PENDING, broken.status);
        assertEquals("RENDER_FAILED", broken.lastErrorCode);
        assertEquals(Status.SENT, row(next, Type.INSTRUCTION_CONFIRMED, RecipientRole.CUSTOMER).status);
    }

    @Test
    void normalModeLeavesQueuedMailsUntouched() {
        long id = confirmed();
        try {
            for (LaunchMode mode : List.of(LaunchMode.NORMAL, LaunchMode.RUN)) {
                LaunchMode.set(mode);
                sender.sendDue();
                given().auth().oauth2(token).get(PATH).then().statusCode(404);
                given().auth().oauth2(partnerToken).get(PARTNER_PATH + "/" + id).then().statusCode(404);
            }
        } finally {
            LaunchMode.set(LaunchMode.TEST);
        }
        assertEquals(0, mailbox.getTotalMessagesSent());
        assertTrue(rows(id).stream().allMatch(e -> e.status == Status.PENDING && e.attempts == 0));
    }

    @Test
    void closureCorrectionSendsNothing() {
        long id = orderCase();
        QuarkusTransaction.requiringNew().run(() -> PartnerTraining.delete("specialistArea.id", areaId));
        reason(id, "closure", revision(id), "Niemand berechtigt").statusCode(200);
        correct(id, revision(id), true).statusCode(200);
        assertEquals(0, count(id));
    }

    @Test
    void contactFieldsAreKeptWhenAbsentAndValidated() {
        Map<String, Object> profile = new HashMap<>(given().auth().oauth2(token).get("/api/company/profile").then().statusCode(200)
                .body("contactEmail", equalTo("kontakt@example.test")).extract().jsonPath().getMap(""));
        profile.remove("id");
        profile.remove("contactEmail");
        profile.put("contactPhone", " +43 1 5 ");
        profile(profile).statusCode(200).body("contactEmail", equalTo("kontakt@example.test"))
                .body("contactPhone", equalTo("+43 1 5"));
        profile.put("contactPhone", "1\n2");
        profile(profile).statusCode(400);
        profile.put("contactPhone", "1");
        profile.put("contactEmail", "keine-adresse");
        profile(profile).statusCode(400);
    }

    private ValidatableResponse profile(Map<String, Object> body) {
        return given().auth().oauth2(token).contentType("application/json").body(body).put("/api/company/profile").then();
    }

    private long confirmed() {
        long id = assignedCase();
        email(CUSTOMER);
        confirm(id, online(acceptedRevision(id)), null).statusCode(200);
        return id;
    }

    private Mail correctedMail(long id, Boolean share) {
        mailbox.clear();
        correct(id, revision(id), share).statusCode(200);
        sender.sendDue();
        return only(CUSTOMER);
    }

    private ValidatableResponse correct(long id, long revision, Boolean share) {
        Map<String, Object> body = new HashMap<>(Map.of("revision", revision, "reason", "Interner Grund"));
        body.put("shareReason", share);
        return given().auth().oauth2(token).contentType("application/json").body(body)
                .post(PATH + "/" + id + "/correction").then();
    }

    private ValidatableResponse retry(long id, long emailId) {
        return given().auth().oauth2(token).contentType("application/json")
                .post(PATH + "/" + id + "/emails/" + emailId + "/retry").then();
    }

    private Mail only(String address) {
        List<Mail> mails = mailbox.getMailsSentTo(address);
        assertEquals(1, mails.size());
        return mails.getFirst();
    }

    private static byte[] bytes(Mail mail) {
        var bytes = io.smallrye.mutiny.Multi.createFrom().publisher(mail.getAttachments().getFirst().getData())
                .collect().asList().await().indefinitely();
        byte[] result = new byte[bytes.size()];
        for (int i = 0; i < result.length; i++) result[i] = bytes.get(i);
        return result;
    }

    private static void transport(RuntimeException error) {
        QuarkusMock.installMockForType(new MailTransport() {
            @Override
            public void send(Mail mail) {
                throw error;
            }
        }, MailTransport.class);
    }

    private void email(String address) {
        QuarkusTransaction.requiringNew().run(() -> Kunde.<Kunde>findById(customerIds.getLast()).email = address);
    }

    private void contact(String email, String phone) {
        QuarkusTransaction.requiringNew().run(() -> {
            CompanyProfile company = CompanyProfile.findById(companyId);
            company.contactEmail = email;
            company.contactPhone = phone;
        });
    }

    private static void makeDue(long id) {
        QuarkusTransaction.requiringNew().run(() ->
                InstructionEmail.update("nextAttemptAt = ?1 where instruction.id = ?2", Instant.now(), id));
    }

    private static List<InstructionEmail> rows(long id) {
        return QuarkusTransaction.requiringNew().call(() ->
                InstructionEmail.<InstructionEmail>list("instruction.id = ?1 order by id", id));
    }

    private static InstructionEmail row(long id, Type type, RecipientRole role) {
        return rows(id).stream().filter(e -> e.type == type && e.recipientRole == role).findFirst().orElseThrow();
    }

    private static int count(long id) {
        return rows(id).size();
    }
}
