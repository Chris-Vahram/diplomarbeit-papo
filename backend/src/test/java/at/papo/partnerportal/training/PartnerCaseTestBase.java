package at.papo.partnerportal.training;

import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.partner.Partner;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.BeforeEach;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static io.restassured.RestAssured.given;

// Adds partner-demo as an eligible, logged-in instructor to the shared case fixture.
abstract class PartnerCaseTestBase extends InstructionCaseTestBase {

    protected static final String PARTNER_PATH = "/api/partner/instructions";
    protected static final byte[] PDF = "%PDF-1.4\nTest\n%%EOF".getBytes(StandardCharsets.US_ASCII);

    protected String partnerToken;
    protected long demoId;

    @BeforeEach
    void assignable() {
        partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
        demoId = QuarkusTransaction.requiringNew().call(() ->
                Partner.<Partner>find("partnerNumber", "PARTNER-DEMO").firstResult().id);
        qualify(demoId);
        qualify(firstId);
    }

    protected long assignedCase() {
        long id = orderCase();
        QuarkusTransaction.requiringNew().run(() ->
                Kunde.<Kunde>findById(customerIds.getLast()).phone = "+43 660 1234567");
        if (!Long.valueOf(demoId).equals(detail(id).extract().jsonPath().getLong("row.assignedPartnerId"))) {
            assign(id, revision(id), demoId, null).statusCode(200);
        }
        return id;
    }

    protected long acceptedRevision(long id) {
        return accept(id, ownRevision(id), null).statusCode(200).extract().jsonPath().getLong("revision");
    }

    protected ValidatableResponse own(long id) {
        return given().auth().oauth2(partnerToken).get(PARTNER_PATH + "/" + id).then().statusCode(200);
    }

    protected long ownRevision(long id) {
        return own(id).extract().jsonPath().getLong("revision");
    }

    protected ValidatableResponse accept(long id, Long revision, String appointment) {
        Map<String, Object> body = new HashMap<>();
        body.put("revision", revision);
        body.put("appointmentOn", appointment);
        return given().auth().oauth2(partnerToken).contentType("application/json").body(body)
                .put(PARTNER_PATH + "/" + id + "/acceptance").then();
    }

    protected static Map<String, String> online(long revision) {
        return new HashMap<>(Map.of("revision", String.valueOf(revision), "proofType", "ONLINE",
                "performedBy", "Eva Müller", "performedOn", LocalDate.now(PartnerTrainingService.ZONE).toString(),
                "note", "Gerät erklärt", "confirmed", "true"));
    }

    protected ValidatableResponse confirm(long id, Map<String, String> form, byte[] file) {
        return confirm(partnerToken, id, form, file);
    }

    protected static ValidatableResponse confirm(String login, long id, Map<String, String> form, byte[] file) {
        var request = given().auth().oauth2(login).contentType("multipart/form-data");
        form.forEach((name, value) -> request.multiPart(new io.restassured.builder.MultiPartSpecBuilder(value)
                .controlName(name).mimeType("text/plain").charset(StandardCharsets.UTF_8).emptyFileName().build()));
        if (file != null) {
            request.multiPart("file", "ordner/formular'.pdf", file, "application/pdf");
        }
        return request.post(PARTNER_PATH + "/" + id + "/confirmation").then();
    }
}
