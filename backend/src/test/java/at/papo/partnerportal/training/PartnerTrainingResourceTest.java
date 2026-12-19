package at.papo.partnerportal.training;

import at.papo.partnerportal.business.BusinessTaxIdentifier;
import at.papo.partnerportal.business.BusinessTaxIdentifierType;
import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.category.SpecialistArea;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.TestCompanies;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.product.ProductGroup;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

@QuarkusTest
class PartnerTrainingResourceTest {

    @Inject
    KeycloakTestTokens tokens;

    private final List<Long> partners = new ArrayList<>();
    private final List<Long> areas = new ArrayList<>();
    private final List<Long> products = new ArrayList<>();
    private String company;
    private final LocalDate today = LocalDate.now(PartnerTrainingService.ZONE);

    @BeforeEach
    void token() {
        company = tokens.tokenFor("company-demo", "company-demo");
    }

    @AfterEach
    void cleanUp() {
        QuarkusTransaction.requiringNew().run(() -> {
            partners.forEach(id -> PartnerTraining.delete("partner.id", id));
            partners.forEach(id -> PartnerOwnership.delete("partner.id", id));
            products.forEach(id -> Product.deleteById(id));
            partners.forEach(id -> Partner.deleteById(id));
            areas.forEach(id -> SpecialistArea.deleteById(id));
        });
    }

    @Test
    void basicTrainingRepetitionAndFutureDate() {
        long partnerId = partner(TestCompanies::one);
        long area = area(TestCompanies::one, true);

        record(partnerId, area, "WIEDERHOLUNG", today.minusDays(10)).statusCode(400)
                .body("message", is("Zuerst eine Grundschulung eintragen."));
        record(partnerId, area, "GRUNDSCHULUNG", today.plusDays(1)).statusCode(400);
        assertEquals(0, count(partnerId));

        record(partnerId, area, "GRUNDSCHULUNG", today.minusDays(20)).statusCode(200);
        row(partnerId, area).body("state", is("GRUNDSCHULUNG"))
                .body("lastBasicTraining", is(today.minusDays(20).toString()))
                .body("lastRepetition", nullValue());

        // Repetition before the only basic training has no basic training "on or before".
        record(partnerId, area, "WIEDERHOLUNG", today.minusDays(21)).statusCode(400);
        record(partnerId, area, "WIEDERHOLUNG", today.minusDays(20)).statusCode(200);
        row(partnerId, area).body("state", is("AKTUELL"));
        given().auth().oauth2(company).when().get(base(partnerId)).then().statusCode(200)
                .body("events", hasSize(2));
    }

    @Test
    void stateBoundaryAt365Days() {
        long partnerId = partner(TestCompanies::one);
        long area = area(TestCompanies::one, true);
        long otherArea = area(TestCompanies::one, true);
        row(partnerId, area).body("state", is("KEINE"));

        record(partnerId, area, "GRUNDSCHULUNG", today.minusDays(800)).statusCode(200);
        record(partnerId, area, "WIEDERHOLUNG", today.minusDays(366)).statusCode(200);
        row(partnerId, area).body("state", is("GRUNDSCHULUNG"));
        record(partnerId, area, "WIEDERHOLUNG", today.minusDays(365)).statusCode(200);
        row(partnerId, area).body("state", is("AKTUELL"));
        row(partnerId, otherArea).body("state", is("KEINE"));

        assertEquals(PartnerTrainingService.State.AKTUELL,
                PartnerTrainingService.state(today.minusDays(500), today.minusDays(100), today));
        assertEquals(PartnerTrainingService.State.GRUNDSCHULUNG,
                PartnerTrainingService.state(today.minusDays(500), today.minusDays(400), today));
    }

    @Test
    void deletingBasicTrainingARepetitionDependsOnIsRejected() {
        long partnerId = partner(TestCompanies::one);
        long area = area(TestCompanies::one, true);
        LocalDate jan = today.minusDays(300);
        long january = id(record(partnerId, area, "GRUNDSCHULUNG", jan));
        long june = id(record(partnerId, area, "GRUNDSCHULUNG", jan.plusDays(150)));
        long march = id(record(partnerId, area, "WIEDERHOLUNG", jan.plusDays(60)));

        delete(partnerId, january).statusCode(409);
        assertEquals(3, count(partnerId));
        // June is not needed by the March repetition; the repetition itself can always go.
        delete(partnerId, june).statusCode(204);
        delete(partnerId, march).statusCode(204);
        delete(partnerId, january).statusCode(204);
        assertEquals(0, count(partnerId));
    }

    @Test
    void foreignIdsAreNotFound() {
        long partnerId = partner(TestCompanies::one);
        long samePartnerCompany = partner(TestCompanies::one);
        long foreignPartner = partner(TestCompanies::two);
        long area = area(TestCompanies::one, true);
        long foreignArea = area(TestCompanies::two, true);
        long event = id(record(partnerId, area, "GRUNDSCHULUNG", today));

        record(partnerId, foreignArea, "GRUNDSCHULUNG", today).statusCode(404);
        record(foreignPartner, area, "GRUNDSCHULUNG", today).statusCode(404);
        given().auth().oauth2(company).when().get(base(foreignPartner)).then().statusCode(404);
        delete(samePartnerCompany, event).statusCode(404);
        delete(foreignPartner, event).statusCode(404);
        // An event of another company, addressed via the own partner.
        long foreignEvent = id(given().auth().oauth2(tokens.tokenFor("company-zwei", "company-zwei"))
                .contentType("application/json").body(body(foreignArea, "GRUNDSCHULUNG", today))
                .when().post(base(foreignPartner) + "/events").then().statusCode(200));
        delete(partnerId, foreignEvent).statusCode(404);
        assertEquals(1, count(partnerId));
        assertEquals(1, count(foreignPartner));
    }

    @Test
    void inactiveAreaAndPartnerRole() {
        long partnerId = partner(TestCompanies::one);
        long inactive = area(TestCompanies::one, false);
        record(partnerId, inactive, "GRUNDSCHULUNG", today).statusCode(400);
        given().auth().oauth2(company).when().get(base(partnerId)).then().statusCode(200)
                .body("areas.find { it.areaId == " + inactive + " }", nullValue());

        String partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
        given().auth().oauth2(partnerToken).when().get(base(partnerId)).then().statusCode(403);
        given().auth().oauth2(partnerToken).contentType("application/json")
                .body(body(inactive, "GRUNDSCHULUNG", today)).when().post(base(partnerId) + "/events")
                .then().statusCode(403);
        long activeArea = area(TestCompanies::one, true);
        long event = id(record(partnerId, activeArea, "GRUNDSCHULUNG", today));
        given().auth().oauth2(partnerToken).when().delete(base(partnerId) + "/events/" + event)
                .then().statusCode(403);
    }

    @Test
    void ownershipPreservesHistoryAndRejectsBadDatesAndDuplicateActiveRecords() {
        long partnerId = partner(TestCompanies::one);
        long areaId = area(TestCompanies::one, true);
        long product = product(TestCompanies::one, areaId, true);
        String path = base(partnerId) + "/ownerships";

        ownership(path, product, today.plusDays(1), "Beleg").statusCode(400);
        ownership(path, product, LocalDate.of(-9999, 1, 1), "Beleg").statusCode(400);
        ownership(path, product, today, "  ").statusCode(400);
        ownership(path, product, today, "x".repeat(256)).statusCode(400);
        ownership(path, product, today, "Beleg" + (char) 0).statusCode(400);
        int id = ownership(path, product, today.minusDays(1), " Beleg 123 ").statusCode(200)
                .body("status", is("AKTIV")).body("proofReference", is("Beleg 123"))
                .body("areaId", is((int) areaId)).extract().path("id");
        ownership(path, product, today, "Neuer Beleg").statusCode(409);

        endOwnership(path, id, today.minusDays(2)).statusCode(400);
        endOwnership(path, id, today.plusDays(1)).statusCode(400);
        endOwnership(path, id, today).statusCode(200).body("status", is("BEENDET"));
        endOwnership(path, id, today.minusDays(1)).statusCode(409);
        ownership(path, product, today, "Neuer Beleg").statusCode(200);
        given().auth().oauth2(company).get(path).then().statusCode(200)
                .body("status", is(List.of("AKTIV", "BEENDET")))
                .body("[1].endedOn", is(today.toString()));
    }

    @Test
    void ownershipChecksQualificationAndCompanyAndPartnerBoundaries() {
        long partnerId = partner(TestCompanies::one);
        long otherPartner = partner(TestCompanies::one);
        long foreignPartner = partner(TestCompanies::two);
        long areaId = area(TestCompanies::one, true);
        long foreignArea = area(TestCompanies::two, true);
        long inactiveArea = area(TestCompanies::one, false);
        String path = base(partnerId) + "/ownerships";

        ownership(path, product(TestCompanies::one, areaId, null), today, "Beleg").statusCode(400);
        ownership(path, product(TestCompanies::one, inactiveArea, true), today, "Beleg").statusCode(400);
        ownership(path, product(TestCompanies::two, foreignArea, true), today, "Beleg").statusCode(404);
        long product = product(TestCompanies::one, areaId, true);
        ownership(base(foreignPartner) + "/ownerships", product, today, "Beleg").statusCode(404);
        int id = ownership(path, product, today, "Beleg").statusCode(200).extract().path("id");
        endOwnership(base(otherPartner) + "/ownerships", id, today).statusCode(404);
        String foreign = tokens.tokenFor("company-zwei", "company-zwei");
        given().auth().oauth2(foreign).get(path).then().statusCode(404);
        given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo"))
                .get(path).then().statusCode(403);
        given().auth().oauth2(company).get(path).then().statusCode(200).body("[0].status", is("AKTIV"));
    }

    @Test
    void parallelOwnershipRequestsCreateOnlyOneActiveRecord() throws Exception {
        long partnerId = partner(TestCompanies::one);
        long areaId = area(TestCompanies::one, true);
        long product = product(TestCompanies::one, areaId, true);
        String path = base(partnerId) + "/ownerships";
        var barrier = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return ownership(path, product, today, "Beleg A").extract().statusCode();
            });
            var second = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return ownership(path, product, today, "Beleg B").extract().statusCode();
            });
            assertEquals(List.of(200, 409), IntStream.of(first.get(20, TimeUnit.SECONDS),
                    second.get(20, TimeUnit.SECONDS)).sorted().boxed().toList());
            given().auth().oauth2(company).get(path).then().statusCode(200).body("$", hasSize(1));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void entitlementNeedsMatchingOwnershipAndBasicTrainingAndActivePartner() {
        long partnerId = partner(TestCompanies::one);
        long areaA = area(TestCompanies::one, true);
        long areaB = area(TestCompanies::one, true);
        long product = product(TestCompanies::one, areaA, true);
        String path = base(partnerId) + "/ownerships";
        record(partnerId, areaB, "GRUNDSCHULUNG", today).statusCode(200);
        row(partnerId, areaB).body("entitled", is(false));
        int id = ownership(path, product, today, "Beleg").statusCode(200).extract().path("id");
        row(partnerId, areaA).body("entitled", is(false)).body("missingCondition", is("Grundschulung fehlt."));
        record(partnerId, areaA, "GRUNDSCHULUNG", today.minusDays(400)).statusCode(200);
        row(partnerId, areaA).body("entitled", is(true)).body("activeOwnerships", is(1));
        row(partnerId, areaB).body("entitled", is(false));
        QuarkusTransaction.requiringNew().run(() -> Partner.<Partner>findById(partnerId).active = false);
        row(partnerId, areaA).body("entitled", is(false)).body("missingCondition", is("Partner ist deaktiviert."));
        QuarkusTransaction.requiringNew().run(() -> Partner.<Partner>findById(partnerId).active = true);
        endOwnership(path, id, today).statusCode(200);
        row(partnerId, areaA).body("entitled", is(false)).body("activeOwnerships", is(0));
    }

    @Test
    void restoredQualificationAndAreaDoNotClearReviewOfExistingOwnership() {
        long partnerId = partner(TestCompanies::one);
        long areaA = area(TestCompanies::one, true);
        long areaB = area(TestCompanies::one, true);
        long product = product(TestCompanies::one, areaA, true);
        String path = base(partnerId) + "/ownerships";
        record(partnerId, areaA, "GRUNDSCHULUNG", today).statusCode(200);
        int id = ownership(path, product, today, "Beleg A").statusCode(200).extract().path("id");

        updateProduct(product, areaA, "NEIN");
        updateProduct(product, areaA, "JA");
        row(partnerId, areaA).body("entitled", is(false)).body("missingCondition", is("Warenbesitz muss geprüft werden."));
        given().auth().oauth2(company).get(path).then().body("[0].reviewRequired", is(true));
        endOwnership(path, id, today).statusCode(200);
        id = ownership(path, product, today, "Beleg B").statusCode(200).extract().path("id");
        row(partnerId, areaA).body("entitled", is(true));

        updateProduct(product, areaB, "JA");
        updateProduct(product, areaA, "JA");
        row(partnerId, areaA).body("entitled", is(false));
        endOwnership(path, id, today).statusCode(200);
        ownership(path, product, today, "Beleg C").statusCode(200);
        row(partnerId, areaA).body("entitled", is(true));

        String code = SpecialistArea.<SpecialistArea>findById(areaA).code;
        given().auth().oauth2(company).contentType("application/json")
                .body(Map.of("code", code, "name", "Fachbereich", "active", false))
                .put("/api/company/specialist-areas/" + areaA).then().statusCode(200);
        row(partnerId, areaA).body("entitled", is(false)).body("missingCondition", is("Fachbereich ist deaktiviert."));
        given().auth().oauth2(company).contentType("application/json")
                .body(Map.of("code", code, "name", "Fachbereich", "active", true))
                .put("/api/company/specialist-areas/" + areaA).then().statusCode(200);
        row(partnerId, areaA).body("entitled", is(false)).body("missingCondition", is("Warenbesitz muss geprüft werden."));
        given().auth().oauth2(company).get(path).then().body("$", hasSize(3));
    }

    @Test
    void parallelQualificationRemovalCannotLeaveNewOwnershipEligible() throws Exception {
        long partnerId = partner(TestCompanies::one);
        long areaId = area(TestCompanies::one, true);
        long product = product(TestCompanies::one, areaId, true);
        String number = Product.<Product>findById(product).articleNumber;
        String path = base(partnerId) + "/ownerships";
        record(partnerId, areaId, "GRUNDSCHULUNG", today).statusCode(200);
        var barrier = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var create = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return ownership(path, product, today, "Beleg").extract().statusCode();
            });
            var remove = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return given().auth().oauth2(company).contentType("application/json")
                        .body(Map.of("articleNumber", number, "name", "Testartikel", "netPrice", 10,
                                "productGroup", "A", "specialistAreaId", areaId, "qualifiesOwnership", "NEIN"))
                        .put("/api/company/products/" + product).statusCode();
            });
            assertEquals(200, remove.get(20, TimeUnit.SECONDS));
            int result = create.get(20, TimeUnit.SECONDS);
            org.junit.jupiter.api.Assertions.assertTrue(result == 200 || result == 400);
            updateProduct(product, areaId, "JA");
            row(partnerId, areaId).body("entitled", is(false));
            var stored = given().auth().oauth2(company).get(path).then().statusCode(200)
                    .body("$", hasSize(result == 200 ? 1 : 0));
            if (result == 200) stored.body("[0].reviewRequired", is(true));
        } finally {
            executor.shutdownNow();
        }
    }

    private void updateProduct(long id, long area, String flag) {
        String number = Product.<Product>findById(id).articleNumber;
        given().auth().oauth2(company).contentType("application/json")
                .body(Map.of("articleNumber", number, "name", "Testartikel", "netPrice", 10,
                        "productGroup", "A", "specialistAreaId", area, "qualifiesOwnership", flag))
                .put("/api/company/products/" + id).then().statusCode(200);
    }

    private ValidatableResponse ownership(String path, long product, LocalDate since, String proofReference) {
        return given().auth().oauth2(company).contentType("application/json")
                .body(Map.of("productId", product, "since", since.toString(), "proofReference", proofReference))
                .post(path).then();
    }

    private ValidatableResponse endOwnership(String path, int id, LocalDate endedOn) {
        return given().auth().oauth2(company).contentType("application/json")
                .body(Map.of("endedOn", endedOn.toString())).put(path + "/" + id + "/end").then();
    }

    private long product(Supplier<CompanyProfile> owner, long areaId, Boolean qualifies) {
        long id = QuarkusTransaction.requiringNew().call(() -> {
            Product product = new Product();
            product.company = owner.get();
            product.name = "Testartikel";
            product.setArticleNumber("OWN-" + System.nanoTime());
            product.setNetPriceAt(BigDecimal.TEN, BigDecimal.valueOf(20));
            product.productGroup = ProductGroup.A;
            product.specialistArea = SpecialistArea.findById(areaId);
            product.qualifiesOwnership = qualifies;
            product.persist();
            return product.id;
        });
        products.add(id);
        return id;
    }

    private ValidatableResponse record(long partnerId, long area, String kind, LocalDate date) {
        return given().auth().oauth2(company).contentType("application/json").body(body(area, kind, date))
                .when().post(base(partnerId) + "/events").then();
    }

    private ValidatableResponse delete(long partnerId, long eventId) {
        return given().auth().oauth2(company).when().delete(base(partnerId) + "/events/" + eventId).then();
    }

    private ValidatableResponse row(long partnerId, long area) {
        return given().auth().oauth2(company).when().get(base(partnerId)).then().statusCode(200)
                .rootPath("areas.find { it.areaId == " + area + " }");
    }

    private static Map<String, Object> body(long area, String kind, LocalDate date) {
        return Map.of("specialistAreaId", area, "kind", kind, "trainedOn", date.toString());
    }

    private static long id(ValidatableResponse response) {
        return response.statusCode(200).extract().<Number>path("id").longValue();
    }

    private static String base(long partnerId) {
        return "/api/company/partners/" + partnerId + "/training";
    }

    private static long count(long partnerId) {
        return QuarkusTransaction.requiringNew().call(() -> PartnerTraining.count("partner.id", partnerId));
    }

    private long partner(Supplier<CompanyProfile> owner) {
        long id = QuarkusTransaction.requiringNew().call(() -> {
            Partner partner = new Partner();
            partner.company = owner.get();
            partner.partnerNumber = "TRAIN-" + System.nanoTime();
            partner.firstName = "Schulung";
            partner.lastName = "Testpartner";
            partner.address = new Address("Teststraße 3", "4020", "Linz", "Österreich");
            partner.taxIdentifier = new BusinessTaxIdentifier("AT", BusinessTaxIdentifierType.VAT_ID, "ATU00000000");
            partner.commissionPercent = BigDecimal.ZERO;
            partner.persist();
            return partner.id;
        });
        partners.add(id);
        return id;
    }

    private long area(Supplier<CompanyProfile> owner, boolean active) {
        long id = QuarkusTransaction.requiringNew().call(() -> {
            SpecialistArea area = new SpecialistArea();
            area.company = owner.get();
            area.code = "T" + (System.nanoTime() % 100_000_000L);
            area.name = "Schulungstest " + area.code;
            area.normalizedName = area.name.toLowerCase();
            area.active = active;
            area.persist();
            return area.id;
        });
        areas.add(id);
        return id;
    }
}
