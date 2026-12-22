package at.papo.partnerportal.training;

import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.order.OrderItem;
import at.papo.partnerportal.partner.Partner;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Acceptance, confirmation and proof by the assigned partner (customer-instruction spec, design C0).
@QuarkusTest
class PartnerInstructionResourceTest extends InstructionCaseTestBase {

    private static final String PARTNER_PATH = "/api/partner/instructions";
    private static final byte[] PDF = "%PDF-1.4\nTest\n%%EOF".getBytes(StandardCharsets.US_ASCII);

    private String partnerToken;
    private long demoId;

    @BeforeEach
    void assignable() {
        partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
        demoId = QuarkusTransaction.requiringNew().call(() ->
                Partner.<Partner>find("partnerNumber", "PARTNER-DEMO").firstResult().id);
        qualify(demoId);
        qualify(firstId);
    }

    @Test
    void acceptanceShowsAppointmentAndPhoneAndRaisesTheRevision() {
        long id = assignedCase();
        String listed = given().auth().oauth2(partnerToken).get(PARTNER_PATH).then().statusCode(200)
                .body("id", hasItem((int) id)).extract().asString();
        assertFalse(listed.contains("Kundengasse") || listed.contains("Kundin"));
        own(id).body("customerName", equalTo("Kundin Einschulung")).body("deliveryAddress.street", equalTo("Kundengasse 7"))
                .body("customerPhone", nullValue()).body("row.acceptedAt", nullValue());

        LocalDate today = LocalDate.now(PartnerTrainingService.ZONE);
        long revision = ownRevision(id);
        accept(id, null, null).statusCode(400);
        accept(id, revision, today.minusDays(1).toString()).statusCode(400);
        accept(id, revision, "morgen").statusCode(400);
        accept(id, revision, "+999999999-12-31").statusCode(400);
        long accepted = accept(id, revision, today.plusDays(2).toString()).statusCode(200)
                .body("customerPhone", equalTo("+43 660 1234567"))
                .body("row.appointmentOn", equalTo(today.plusDays(2).toString()))
                .extract().jsonPath().getLong("revision");
        assertTrue(accepted > revision);
        assertEquals(accepted, ownRevision(id));
        accept(id, revision, null).statusCode(409);
        detail(id).body("row.appointmentOn", equalTo(today.plusDays(2).toString()))
                .body("history.last().acceptedAt", not(nullValue()));
        // A second call changes the appointment only.
        String acceptedAt = own(id).extract().path("row.acceptedAt");
        accept(id, accepted, null).statusCode(200).body("row.appointmentOn", nullValue())
                .body("row.acceptedAt", equalTo(acceptedAt));
    }

    @Test
    void onlineFormConfirmsOnceAndIdenticalRetryKeepsTheResult() throws Exception {
        long id = assignedCase();
        confirm(id, online(ownRevision(id)), null).statusCode(409).body("message", containsString("zuerst annehmen"));
        long revision = acceptedRevision(id);
        Map<String, String> form = online(revision);
        List<Integer> codes = race(() -> confirm(id, form, null).extract().statusCode(),
                () -> confirm(id, form, null).extract().statusCode());
        assertEquals(List.of(200, 200), codes);
        assertEquals(1, proofs(id));
        own(id).body("row.status", equalTo("NACHWEIS_VORHANDEN")).body("customerPhone", nullValue())
                .body("proof.performedBy", equalTo("Eva Müller")).body("proof.type", equalTo("ONLINE"));
        detail(id).body("proof.note", equalTo("Gerät erklärt")).body("result.by", equalTo("Eva Müller"));

        Map<String, String> other = new HashMap<>(form);
        other.put("performedBy", "Eva Müller G");
        other.put("note", "erät erklärt");
        confirm(id, other, null).statusCode(409);
        // Only the proof reference tells these apart.
        for (String[] changed : new String[][] {{"note", "Gerät erklärt."}, {"note", ""},
                {"performedOn", LocalDate.now(PartnerTrainingService.ZONE).plusDays(1).toString()}}) {
            Map<String, String> different = new HashMap<>(form);
            different.put(changed[0], changed[1]);
            confirm(id, different, null).statusCode(409);
        }
        accept(id, ownRevision(id), null).statusCode(409);
        // An online form has no file.
        given().auth().oauth2(partnerToken).get(PARTNER_PATH + "/" + id + "/proof").then().statusCode(404);
        given().auth().oauth2(token).get(PATH + "/" + id + "/proof").then().statusCode(404);

        reason(id, "correction", revision(id), "Falscher Termin").statusCode(200);
        confirm(id, form, null).statusCode(409);
        String corrected = own(id).body("row.corrected", equalTo(true)).extract().asString();
        assertFalse(corrected.contains("Falscher Termin"));
    }

    @Test
    void paperFormIsCheckedStoredAndOnlyVisibleToPartnerAndCompany() {
        long id = assignedCase();
        long revision = acceptedRevision(id);
        Map<String, String> form = online(revision);
        confirm(id, form, PDF).statusCode(400); // online form with a file
        form.put("proofType", "PAPER");
        confirm(id, form, null).statusCode(400);
        confirm(id, form, "kein PDF".getBytes(StandardCharsets.UTF_8)).statusCode(400);
        byte[] large = new byte[10 * 1024 * 1024 + 1];
        System.arraycopy(PDF, 0, large, 0, PDF.length);
        confirm(id, form, large).statusCode(413);
        assertUnconfirmed(id, revision);

        form.put("note", "a\r\n" + "b".repeat(998)); // 1000 characters in the browser
        confirm(id, form, PDF).statusCode(200).body("proof.filename", equalTo("formular_.pdf"))
                .body("proof.note", equalTo("a\n" + "b".repeat(998)));
        confirm(id, form, PDF).statusCode(200);
        confirm(id, form, "%PDF-1.4\nTesx\n%%EOF".getBytes(StandardCharsets.US_ASCII)).statusCode(409);
        assertEquals(1, proofs(id));
        for (String[] reader : new String[][] {{partnerToken, PARTNER_PATH}, {token, PATH}}) {
            assertArrayEquals(PDF, given().auth().oauth2(reader[0]).get(reader[1] + "/" + id + "/proof").then()
                    .statusCode(200).header("Content-Type", containsString("application/pdf"))
                    .header("Cache-Control", containsString("no-store"))
                    .header("X-Content-Type-Options", equalTo("nosniff"))
                    .header("Content-Disposition", equalTo("attachment; filename=\"formular_.pdf\"")).extract().asByteArray());
        }
        given().auth().oauth2(tokens.tokenFor("company-zwei", "company-zwei")).get(PATH + "/" + id + "/proof")
                .then().statusCode(404);
        given().auth().oauth2(tokens.tokenFor("partner-zwei", "partner-zwei")).get(PARTNER_PATH + "/" + id + "/proof")
                .then().statusCode(404);
    }

    @Test
    void invalidConfirmationStoresNothing() {
        long id = assignedCase();
        long revision = acceptedRevision(id);
        LocalDate today = LocalDate.now(PartnerTrainingService.ZONE);
        for (String[] wrong : new String[][] {{"revision", ""}, {"revision", "x"}, {"confirmed", "false"},
                {"performedBy", " "}, {"performedBy", "x".repeat(121)}, {"performedBy", "Eva\u0000"},
                {"performedOn", ""}, {"performedOn", today.plusDays(1).toString()},
                {"performedOn", today.minusDays(1).toString()}, {"note", "x".repeat(1001)}, {"note", "a\u0000b"},
                {"proofType", "FOTO"}}) {
            Map<String, String> form = online(revision);
            form.put(wrong[0], wrong[1]);
            confirm(id, form, null).statusCode(400);
        }
        confirm(id, online(revision - 1), null).statusCode(409);
        assertUnconfirmed(id, revision);

        // Eligibility lost between acceptance and confirmation.
        QuarkusTransaction.requiringNew().run(() ->
                PartnerTraining.delete("partner.id = ?1 and specialistArea.id = ?2", demoId, areaId));
        confirm(id, online(revision), null).statusCode(409);
        assertUnconfirmed(id, revision);
    }

    @Test
    void reassignmentEndsAccessAndStartsWithoutAcceptance() {
        long id = assignedCase();
        long revision = acceptedRevision(id);
        assign(id, revision, firstId, "Krank").statusCode(200)
                .body("row.acceptedAt", nullValue()).body("history.last().acceptedAt", nullValue())
                .body("history[-2].acceptedAt", not(nullValue()));
        assertHidden(partnerToken, id, 404);
        given().auth().oauth2(partnerToken).get(PARTNER_PATH).then().body("id", not(hasItem((int) id)));

        assign(id, revision(id), demoId, null).statusCode(200);
        String shown = own(id).body("row.acceptedAt", nullValue()).body("customerPhone", nullValue())
                .extract().asString();
        assertFalse(shown.contains("Krank") || shown.contains("Ersatz Eins"));
        confirm(id, online(ownRevision(id)), null).statusCode(409);
    }

    @Test
    void closedForeignAndOtherSourceCasesAreHidden() {
        long id = assignedCase();
        assertHidden(tokens.tokenFor("partner-zwei", "partner-zwei"), id, 404);
        assertHidden(token, id, 403);
        given().get(PARTNER_PATH).then().statusCode(401);

        long orderId = orderIds.getFirst();
        long positionId = QuarkusTransaction.requiringNew().call(() ->
                OrderItem.<OrderItem>find("order.id", orderId).firstResult().id);
        assertHidden(partnerToken, service.startPilot(companyId, new CustomerInstructionService.PilotOrder(
                orderId, positionId, demoId, areaId, 1, false, true, false)).orElseThrow().caseId(), 404);

        acceptedRevision(id);
        QuarkusTransaction.requiringNew().run(() -> PartnerTraining.delete("specialistArea.id", areaId));
        reason(id, "closure", revision(id), "Niemand berechtigt").statusCode(200);
        assertHidden(partnerToken, id, 404);
    }

    @Test
    void reassignmentRacesNeverFailWithAServerError() throws Exception {
        for (boolean confirmation : new boolean[] {false, true}) {
            long id = assignedCase();
            long revision = confirmation ? acceptedRevision(id) : ownRevision(id);
            List<Integer> codes = race(() -> assign(id, revision, firstId, null).extract().statusCode(),
                    () -> (confirmation ? confirm(id, online(revision), null) : accept(id, revision, null))
                            .extract().statusCode());
            assertEquals(1, codes.stream().filter(code -> code == 200).count(), codes.toString());
            assertTrue(codes.stream().allMatch(code -> List.of(200, 404, 409).contains(code)), codes.toString());
            assertEquals(confirmation && codes.get(1) == 200 ? 1 : 0, proofs(id));
        }
    }

    private long assignedCase() {
        long id = orderCase();
        QuarkusTransaction.requiringNew().run(() ->
                Kunde.<Kunde>findById(customerIds.getLast()).phone = "+43 660 1234567");
        if (!Long.valueOf(demoId).equals(detail(id).extract().jsonPath().getLong("row.assignedPartnerId"))) {
            assign(id, revision(id), demoId, null).statusCode(200);
        }
        return id;
    }

    private long acceptedRevision(long id) {
        return accept(id, ownRevision(id), null).statusCode(200).extract().jsonPath().getLong("revision");
    }

    private ValidatableResponse own(long id) {
        return given().auth().oauth2(partnerToken).get(PARTNER_PATH + "/" + id).then().statusCode(200);
    }

    private long ownRevision(long id) {
        return own(id).extract().jsonPath().getLong("revision");
    }

    private ValidatableResponse accept(long id, Long revision, String appointment) {
        Map<String, Object> body = new HashMap<>();
        body.put("revision", revision);
        body.put("appointmentOn", appointment);
        return given().auth().oauth2(partnerToken).contentType("application/json").body(body)
                .put(PARTNER_PATH + "/" + id + "/acceptance").then();
    }

    private static Map<String, String> online(long revision) {
        return new HashMap<>(Map.of("revision", String.valueOf(revision), "proofType", "ONLINE",
                "performedBy", "Eva Müller", "performedOn", LocalDate.now(PartnerTrainingService.ZONE).toString(),
                "note", "Gerät erklärt", "confirmed", "true"));
    }

    private ValidatableResponse confirm(long id, Map<String, String> form, byte[] file) {
        return confirm(partnerToken, id, form, file);
    }

    private static ValidatableResponse confirm(String login, long id, Map<String, String> form, byte[] file) {
        var request = given().auth().oauth2(login).contentType("multipart/form-data");
        form.forEach((name, value) -> request.multiPart(new io.restassured.builder.MultiPartSpecBuilder(value)
                .controlName(name).mimeType("text/plain").charset(StandardCharsets.UTF_8).emptyFileName().build()));
        if (file != null) {
            request.multiPart("file", "ordner/formular'.pdf", file, "application/pdf");
        }
        return request.post(PARTNER_PATH + "/" + id + "/confirmation").then();
    }

    private void assertHidden(String login, long id, int status) {
        given().auth().oauth2(login).get(PARTNER_PATH + "/" + id).then().statusCode(status);
        given().auth().oauth2(login).get(PARTNER_PATH + "/" + id + "/proof").then().statusCode(status);
        given().auth().oauth2(login).contentType("application/json").body(Map.of("revision", 0))
                .put(PARTNER_PATH + "/" + id + "/acceptance").then().statusCode(status);
        confirm(login, id, online(0), null).statusCode(status);
    }

    private void assertUnconfirmed(long id, long revision) {
        assertEquals(0, proofs(id));
        detail(id).body("row.status", equalTo("ZUGETEILT")).body("result", nullValue())
                .body("revision", equalTo((int) revision));
    }

    private static long proofs(long id) {
        return QuarkusTransaction.requiringNew().call(() -> InstructionProof.count("instruction.id", id));
    }

    private static List<Integer> race(Callable<Integer> first, Callable<Integer> second) throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var running = List.of(first, second).stream().map(call -> pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return call.call();
            })).toList();
            List<Integer> codes = new ArrayList<>();
            for (var result : running) codes.add(result.get(30, TimeUnit.SECONDS));
            return codes;
        }
    }
}
