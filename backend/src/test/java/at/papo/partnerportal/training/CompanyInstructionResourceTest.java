package at.papo.partnerportal.training;

import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.order.OrderItem;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.support.TestCompanies;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

// Company management of local order cases (customer-instruction spec, design B0).
@QuarkusTest
class CompanyInstructionResourceTest extends InstructionCaseTestBase {

    @Test
    void listAndDetailShowTheCaseWithOrderSnapshotAndCandidates() {
        qualify(firstId);
        long id = orderCase();
        qualify(secondId);
        System.clearProperty(PILOT_ARTICLES); // existing cases stay editable without the trigger

        String row = "find { it.id == " + id + " }.";
        ValidatableResponse list = given().auth().oauth2(token).get(PATH).then().statusCode(200)
                .body(row + "orderId", equalTo(orderIds.getFirst().intValue()))
                .body(row + "articleName", equalTo("Testgerät"))
                .body(row + "sellerName", equalTo("Test Verkauf"))
                .body(row + "assignedPartnerName", equalTo("Test Ersatz Eins"))
                .body(row + "status", equalTo("ZUGETEILT"));
        String listed = list.extract().asString();
        assertFalse(listed.contains("Kundengasse") || listed.contains("Kundin Einschulung"));

        // The customer moves later: the case keeps the address of the order.
        QuarkusTransaction.requiringNew().run(() ->
                Kunde.<Kunde>findById(customerIds.getFirst()).address.street = "Neue Straße 9");
        detail(id).body("customerName", equalTo("Kundin Einschulung"))
                .body("deliveryAddress.street", equalTo("Kundengasse 7"))
                .body("history.size()", equalTo(1))
                .body("history[0].assignedBy", nullValue())
                .body("candidates.id", contains((int) secondId, (int) firstId))
                .body("candidates.openCases", contains(0, 1))
                .body("result", nullValue()).body("correction", nullValue());
    }

    @Test
    void assignmentStoresOptionalReasonAndRejectsStaleOrInvalidInput() {
        long id = orderCase();
        qualify(firstId);
        qualify(secondId);
        long revision = revision(id);

        assign(id, null, firstId, null).statusCode(400);
        assign(id, revision, firstId, "ab").statusCode(400);
        assign(id, revision, firstId, "Grund\u0000").statusCode(400);
        assign(id, revision, firstId, "x".repeat(501)).statusCode(400);
        assign(id, revision, null, null).statusCode(400);
        assign(id, revision, sellerId, null).statusCode(400);
        given().auth().oauth2(token).contentType("application/json").put(PATH + "/" + id + "/assignment")
                .then().statusCode(400);
        detail(id).body("history", empty()).body("row.status", equalTo("ZUTEILUNG_ERFORDERLICH"));

        assign(id, revision, firstId, "  Näher am Kunden  ").statusCode(200)
                .body("row.assignedPartnerId", equalTo((int) firstId))
                .body("history[0].assignedBy", equalTo("company-demo"))
                .body("history[0].reason", equalTo("Näher am Kunden"));
        assign(id, revision, secondId, null).statusCode(409);
        assign(id, revision(id), secondId, " ").statusCode(200)
                .body("history.partnerName", contains("Test Ersatz Eins", "Test Ersatz Zwei"))
                .body("history[1].reason", nullValue());
        // Choosing the current partner again changes nothing.
        assign(id, revision(id), secondId, "Nochmals").statusCode(200).body("history.size()", equalTo(2));
    }

    @Test
    void competingAssignmentsLetOnlyOneSucceed() throws Exception {
        long id = orderCase();
        qualify(firstId);
        qualify(secondId);
        long revision = revision(id);
        CyclicBarrier barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var results = List.of(firstId, secondId).stream().map(partnerId -> pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return assign(id, revision, partnerId, null).extract().statusCode();
            })).toList();
            List<Integer> codes = new ArrayList<>();
            for (var result : results) codes.add(result.get(30, TimeUnit.SECONDS));
            assertEquals(List.of(200, 409), codes.stream().sorted().toList());
        }
        detail(id).body("history.size()", equalTo(1));
    }

    @Test
    void closureNeedsNoCandidateAndCorrectionKeepsTheOriginal() {
        long id = orderCase();
        qualify(firstId);
        long revision = revision(id);
        reason(id, "closure", revision, "Niemand verfügbar").statusCode(409);
        QuarkusTransaction.requiringNew().run(() -> Partner.<Partner>findById(firstId).active = false);
        detail(id).body("candidates", empty());
        reason(id, "correction", revision, "Noch kein Ergebnis").statusCode(409);
        reason(id, "closure", revision, " ").statusCode(400);
        reason(id, "closure", null, "Niemand verfügbar").statusCode(400);
        for (int attempt = 0; attempt < 2; attempt++) { // identical retry returns the same result
            reason(id, "closure", revision, "Niemand verfügbar").statusCode(200)
                    .body("row.status", equalTo("KEINE_BERECHTIGTE_PERSON"))
                    .body("result.reason", equalTo("Niemand verfügbar"))
                    .body("result.by", equalTo("company-demo"));
        }
        QuarkusTransaction.requiringNew().run(() -> Partner.<Partner>findById(firstId).active = true);
        long closed = revision(id);
        assign(id, closed, firstId, null).statusCode(409);
        detail(id).body("candidates", empty());
        for (int attempt = 0; attempt < 2; attempt++) {
            reason(id, "correction", closed, "Irrtümlich abgeschlossen").statusCode(200)
                    .body("row.corrected", equalTo(true))
                    .body("result.reason", equalTo("Niemand verfügbar"))
                    .body("correction.reason", equalTo("Irrtümlich abgeschlossen"));
        }
        reason(id, "correction", revision(id), "Zweite Korrektur").statusCode(409);
        reason(id, "closure", revision, "Niemand verfügbar").statusCode(409);
    }

    @Test
    void confirmedCaseCanOnlyBeCorrected() {
        qualify(sellerId);
        long id = orderCase();
        service.confirmPilot(companyId, id, revision(id), sellerId, "Testperson", "Testbeleg");
        detail(id).body("row.status", equalTo("NACHWEIS_VORHANDEN")).body("result.by", equalTo("Testperson"))
                .body("result.reason", nullValue()).body("candidates", empty());
        reason(id, "closure", revision(id), "Niemand verfügbar").statusCode(409);
        reason(id, "correction", revision(id), "Falscher Termin").statusCode(200)
                .body("result.by", equalTo("Testperson")).body("correction.reason", equalTo("Falscher Termin"));
    }

    @Test
    void foreignOtherSourceAndPartnerAccessIsDenied() {
        long id = orderCase();
        qualify(firstId);
        long orderId = orderIds.getFirst();
        long positionId = QuarkusTransaction.requiringNew().call(() ->
                OrderItem.<OrderItem>find("order.id", orderId).firstResult().id);
        long synthetic = service.startPilot(companyId, new CustomerInstructionService.PilotOrder(
                orderId, positionId, sellerId, areaId, 1, false, true, false)).orElseThrow().caseId();
        long stored = service.startStored(companyId, orderId, positionId, true).orElseThrow().caseId();
        given().auth().oauth2(token).get(PATH).then().statusCode(200)
                .body("id", hasItem((int) id)).body("id", not(hasItem((int) synthetic)))
                .body("id", not(hasItem((int) stored)));
        for (long hidden : new long[] {synthetic, stored, Long.MAX_VALUE}) assertHidden(token, hidden, 404);

        String foreign = tokens.tokenFor("company-zwei", "company-zwei");
        given().auth().oauth2(foreign).get(PATH).then().statusCode(200).body("id", not(hasItem((int) id)));
        assertHidden(foreign, id, 404);
        String partner = tokens.tokenFor("partner-demo", "partner-demo");
        given().auth().oauth2(partner).get(PATH).then().statusCode(403);
        assertHidden(partner, id, 403);
        given().get(PATH).then().statusCode(401);
        detail(id).body("revision", equalTo(0)).body("history", empty());
    }

    @Test
    void missingOrForeignOrderPositionShowsNoOrderDataButStaysAssignable() {
        long id = orderCase();
        qualify(firstId);
        long other = orderCase();
        // Position of another order: position and order no longer match together.
        QuarkusTransaction.requiringNew().run(() -> Order.getEntityManager().createNativeQuery(
                "update customer_instruction set order_reference = 900000000 where id = ?1")
                .setParameter(1, id).executeUpdate());
        given().auth().oauth2(token).get(PATH).then().statusCode(200)
                .body("find { it.id == " + id + " }.articleName", nullValue())
                .body("find { it.id == " + other + " }.articleName", equalTo("Testgerät"));
        detail(id).body("customerName", nullValue()).body("deliveryAddress", nullValue());
        assign(id, revision(id), firstId, null).statusCode(200);

        // Matching position and order, but the order belongs to a partner of company two.
        long foreignPartner = QuarkusTransaction.requiringNew().call(() ->
                Partner.<Partner>find("company", TestCompanies.two()).firstResult().id);
        QuarkusTransaction.requiringNew().run(() ->
                Order.update("partner.id = ?1 where id = ?2", foreignPartner, orderIds.getLast()));
        detail(other).body("customerName", nullValue()).body("row.articleName", nullValue());
    }

    private void assertHidden(String login, long id, int status) {
        Map<String, Object> assignment = Map.of("revision", 0, "partnerId", firstId);
        Map<String, Object> reason = Map.of("revision", 0, "reason", "Nicht erlaubt");
        given().auth().oauth2(login).get(PATH + "/" + id).then().statusCode(status);
        given().auth().oauth2(login).contentType("application/json").body(assignment)
                .put(PATH + "/" + id + "/assignment").then().statusCode(status);
        for (String action : List.of("closure", "correction")) {
            given().auth().oauth2(login).contentType("application/json").body(reason)
                    .post(PATH + "/" + id + "/" + action).then().statusCode(status);
        }
    }
}
