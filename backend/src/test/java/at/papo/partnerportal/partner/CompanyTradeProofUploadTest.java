package at.papo.partnerportal.partner;

import at.papo.partnerportal.business.BusinessTaxIdentifier;
import at.papo.partnerportal.business.BusinessTaxIdentifierType;
import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.business.TradeRegisterIdentifier;
import at.papo.partnerportal.business.TradeRegisterIdentifierType;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.TestCompanies;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@QuarkusTest
class CompanyTradeProofUploadTest {

    private static final byte[] PDF = "%PDF-1.7\n%%EOF".getBytes(StandardCharsets.US_ASCII);

    @Inject
    KeycloakTestTokens tokens;

    private final List<Long> createdPartners = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        QuarkusTransaction.requiringNew().run(() -> createdPartners.forEach(id -> {
            PartnerTradeProof.delete("partner.id", id);
            Partner.deleteById(id);
        }));
    }

    @Test
    void companyUploadsReplacesAndGuardsVersion() {
        String company = tokens.tokenFor("company-demo", "company-demo");
        long partnerId = createPartner(TestCompanies::one, true);
        String base = "/api/company/partners/" + partnerId + "/trade-proof";

        upload(company, null, "GISA-1").post(base).then().statusCode(400);
        assertEquals(0, PartnerTradeProof.count("partner.id", partnerId));

        String first = upload(company, "NONE", "GISA-1").post(base).then().statusCode(200)
                .body("status", is("PENDING")).body("uploadedBy", is("COMPANY"))
                .body("registerIdentifier.value", is("GISA-1")).extract().path("version");

        // Empty-slot precondition no longer holds once a proof exists.
        upload(company, "NONE", "GISA-X").post(base).then().statusCode(409);

        String second = upload(company, first, "GISA-2").post(base).then().statusCode(200)
                .body("uploadedBy", is("COMPANY")).extract().path("version");
        // Second writer with the same seen version loses.
        upload(company, first, "GISA-3").post(base).then().statusCode(409);

        // Invalid file keeps the current proof.
        given().auth().oauth2(company).multiPart("expectedVersion", second)
                .multiPart("registerCountry", "AT").multiPart("registerType", "GISA")
                .multiPart("registerValue", "GISA-4")
                .multiPart("file", "x.png", PDF, "image/png")
                .when().post(base).then().statusCode(400);
        given().auth().oauth2(company).when().get(base).then().statusCode(200)
                .body("version", is(second)).body("registerIdentifier.value", is("GISA-2"));

        given().auth().oauth2(company).queryParam("version", first)
                .when().get(base + "/download").then().statusCode(409);
        given().auth().oauth2(company).queryParam("version", second)
                .when().get(base + "/download").then().statusCode(200);
    }

    @Test
    void concurrentCompanyUploadsWithSameVersionKeepOnlyTheWinner() throws Exception {
        String company = tokens.tokenFor("company-demo", "company-demo");
        long partnerId = createPartner(TestCompanies::one, true);
        String path = "/api/company/partners/" + partnerId + "/trade-proof";
        String version = upload(company, "NONE", "INITIAL").post(path).then().statusCode(200)
                .extract().path("version");
        var ready = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> {
                RequestSpecification request = upload(company, version, "FIRST");
                ready.await(10, TimeUnit.SECONDS);
                return request.post(path);
            });
            var second = executor.submit(() -> {
                RequestSpecification request = upload(company, version, "SECOND");
                ready.await(10, TimeUnit.SECONDS);
                return request.post(path);
            });
            Response a = first.get(20, TimeUnit.SECONDS);
            Response b = second.get(20, TimeUnit.SECONDS);
            assertEquals(List.of(200, 409), java.util.stream.Stream.of(a, b)
                    .map(Response::statusCode).sorted().toList());
            Response winner = a.statusCode() == 200 ? a : b;
            String winnerValue = a.statusCode() == 200 ? "FIRST" : "SECOND";
            given().auth().oauth2(company).get(path).then().statusCode(200)
                    .body("version", is(winner.jsonPath().getString("version")))
                    .body("registerIdentifier.value", is(winnerValue))
                    .body("status", is("PENDING")).body("uploadedBy", is("COMPANY"));
            assertEquals(1, PartnerTradeProof.count("partner.id", partnerId));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void companyUploadsForInactivePartnerWithoutChangingActivation() {
        String company = tokens.tokenFor("company-demo", "company-demo");
        long partnerId = createPartner(TestCompanies::one, false);

        upload(company, "NONE", "GISA-INACTIVE").post("/api/company/partners/" + partnerId + "/trade-proof")
                .then().statusCode(200).body("uploadedBy", is("COMPANY"));
        assertFalse(QuarkusTransaction.requiringNew().call(() -> Partner.<Partner>findById(partnerId).active));
    }

    @Test
    void otherCompanyPartnerIsNotFoundAndKeepsItsProof() {
        String company = tokens.tokenFor("company-demo", "company-demo");
        long foreignId = createPartner(TestCompanies::two, true);
        String version = QuarkusTransaction.requiringNew().call(() -> {
            PartnerTradeProof proof = new PartnerTradeProof();
            proof.partner = Partner.findById(foreignId);
            proof.registerIdentifier = new TradeRegisterIdentifier("AT", TradeRegisterIdentifierType.GISA, "FOREIGN");
            proof.version = "foreign-version";
            proof.data = PDF;
            proof.contentType = "application/pdf";
            proof.filename = "foreign.pdf";
            proof.sizeBytes = PDF.length;
            proof.uploadedAt = Instant.now();
            proof.status = PartnerTradeProofStatus.ACCEPTED;
            proof.persist();
            return proof.version;
        });

        upload(company, version, "GISA-HIJACK").post("/api/company/partners/" + foreignId + "/trade-proof")
                .then().statusCode(404);
        PartnerTradeProof stored = QuarkusTransaction.requiringNew()
                .call(() -> PartnerTradeProof.<PartnerTradeProof>find("partner.id", foreignId).firstResult());
        assertEquals(version, stored.version);
        assertEquals("FOREIGN", stored.registerIdentifier.value);
    }

    @Test
    void partnerSeesCompanyUploadAndOwnReplacementIsPartner() {
        String company = tokens.tokenFor("company-demo", "company-demo");
        String partner = tokens.tokenFor("partner-demo", "partner-demo");
        long partnerId = Partner.<Partner>find("partnerNumber", "PARTNER-DEMO").firstResult().id;
        String base = "/api/company/partners/" + partnerId + "/trade-proof";

        upload(partner, null, "GISA-P").post(base).then().statusCode(403);

        String current = given().auth().oauth2(company).when().get(base).then().statusCode(200)
                .extract().path("version");
        upload(company, current == null ? "NONE" : current, "GISA-C").post(base).then().statusCode(200);
        given().auth().oauth2(partner).when().get("/api/partner/trade-proof").then().statusCode(200)
                .body("uploadedBy", is("COMPANY")).body("status", is("PENDING"));

        upload(partner, null, "GISA-P").post("/api/partner/trade-proof").then().statusCode(200)
                .body("uploadedBy", is("PARTNER"));
        given().auth().oauth2(company).when().get(base).then().body("uploadedBy", is("PARTNER"));
    }

    @Test
    void legacyProofWithoutCompanyVersionCountsAsPartner() {
        PartnerTradeProof proof = new PartnerTradeProof();
        proof.version = "v1";
        assertEquals(PartnerTradeProofSource.PARTNER, proof.uploadedBy());
        proof.companyUploadVersion = "v0";
        assertEquals(PartnerTradeProofSource.PARTNER, proof.uploadedBy());
        proof.companyUploadVersion = "v1";
        assertEquals(PartnerTradeProofSource.COMPANY, proof.uploadedBy());
    }

    private RequestSpecification upload(String token, String expectedVersion, String registerValue) {
        RequestSpecification request = given().auth().oauth2(token)
                .multiPart("registerCountry", "AT").multiPart("registerType", "GISA")
                .multiPart("registerValue", registerValue)
                .multiPart("file", "gewerbe.pdf", PDF, "application/pdf");
        if (expectedVersion != null) {
            request = request.multiPart("expectedVersion", expectedVersion);
        }
        return request.when();
    }

    private long createPartner(Supplier<CompanyProfile> company, boolean active) {
        long id = QuarkusTransaction.requiringNew().call(() -> {
            Partner partner = new Partner();
            partner.company = company.get();
            partner.partnerNumber = "PROOF-" + System.nanoTime();
            partner.companyName = "Nachweis Testpartner";
            partner.address = new Address("Teststraße 2", "4020", "Linz", "Österreich");
            partner.taxIdentifier = new BusinessTaxIdentifier("AT", BusinessTaxIdentifierType.VAT_ID, "ATU00000000");
            partner.commissionPercent = BigDecimal.ZERO;
            partner.active = active;
            partner.persist();
            return partner.id;
        });
        createdPartners.add(id);
        return id;
    }
}
