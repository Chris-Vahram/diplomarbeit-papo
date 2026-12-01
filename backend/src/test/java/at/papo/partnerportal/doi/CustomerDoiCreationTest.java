package at.papo.partnerportal.doi;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.common.AddressRequest;
import at.papo.partnerportal.customer.DoiStatus;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.customer.KundeOrigin;
import at.papo.partnerportal.customer.KundeRequest;
import at.papo.partnerportal.customer.KundeService;
import at.papo.partnerportal.mail.CustomerEmail;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.seed.DemoDataSeeder;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.TestCompanies;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static at.papo.partnerportal.doi.DoiTestSupport.ALL_CHECKED;
import static at.papo.partnerportal.doi.DoiTestSupport.body;
import static at.papo.partnerportal.doi.DoiTestSupport.createId;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// customer-double-opt-in spec "Mandatory authorization on end-customer creation" and
// "DOI status lifecycle" (task 2.1).
@QuarkusTest
class CustomerDoiCreationTest {

    @Inject
    KeycloakTestTokens tokens;

    @Inject
    KundeService kundeService;

    String token;

    @BeforeEach
    void setUp() {
        token = tokens.tokenFor("partner-demo", "partner-demo");
    }

    private long kundeCount() {
        return QuarkusTransaction.requiringNew().call(() -> Kunde.count());
    }

    private long authorizationCount() {
        return QuarkusTransaction.requiringNew().call(() -> CustomerAuthorization.count());
    }

    @Test
    void creationWithoutAllFourCheckboxesIsRejectedAndSavesNothing() {
        String[] variants = {
                null,
                "{\"authorization\":false,\"privacy\":true,\"withdrawal\":true,\"terms\":true}",
                "{\"authorization\":true,\"privacy\":false,\"withdrawal\":true,\"terms\":true}",
                "{\"authorization\":true,\"privacy\":true,\"withdrawal\":false,\"terms\":true}",
                "{\"authorization\":true,\"privacy\":true,\"terms\":true}",
        };
        long kunden = kundeCount();
        long records = authorizationCount();
        for (String authorization : variants) {
            given().auth().oauth2(token).contentType("application/json")
                    .body(body("Ohne Haken", "haken@example.at", authorization))
                    .when().post("/api/partner/customers")
                    .then().statusCode(400)
                    .body("message", is("Bitte alle vier Bestätigungen ankreuzen."));
        }
        assertEquals(kunden, kundeCount());
        assertEquals(records, authorizationCount());
    }

    @Test
    void creationWithoutEmailIsRejected() {
        long kunden = kundeCount();
        given().auth().oauth2(token).contentType("application/json")
                .body(body("Ohne Mail", null, ALL_CHECKED))
                .when().post("/api/partner/customers")
                .then().statusCode(400);
        assertEquals(kunden, kundeCount());
    }

    @Test
    void validCreationStartsDoiAndRecordsAuthorization() {
        Instant before = Instant.now();
        long id = createId(token, "Ermächtigt", "ermaechtigt@example.at");

        QuarkusTransaction.requiringNew().run(() -> {
            Kunde kunde = Kunde.findById(id);
            assertEquals(DoiStatus.OFFEN, kunde.doiStatus);
            Duration untilDeadline = Duration.between(before, kunde.doiDeadline);
            assertTrue(untilDeadline.compareTo(Duration.ofDays(14)) >= 0
                    && untilDeadline.compareTo(Duration.ofDays(14).plusMinutes(1)) < 0, untilDeadline.toString());

            CustomerAuthorization record = CustomerAuthorization.find("kundeId", id).firstResult();
            assertEquals(kunde.ownerPartner.id, record.partnerId);
            assertEquals(kunde.ownerPartner.company.id, record.companyId);
            assertEquals(DemoDataSeeder.PARTNER_DEMO_SUBJECT, record.loginSubject);
            assertNotNull(record.processId);
            assertNotNull(record.confirmedAt);
            assertEquals(LegalVersions.AUTHORIZATION_TEXT_VERSION, record.authorizationTextVersion);
            assertNotNull(record.privacyVersion);
            assertNotNull(record.withdrawalVersion);
            assertNotNull(record.termsVersion);
            assertEquals(1, CustomerDoiToken.count("kunde.id = ?1 and kind = ?2 and usedAt is null",
                    id, CustomerDoiToken.Kind.INITIAL));
        });

        given().auth().oauth2(token).when().get("/api/partner/customers")
                .then().statusCode(200)
                .body("find { it.id == " + id + " }.doiStatus", is("OFFEN"))
                .body("find { it.id == " + id + " }.doiLegacy", is(false))
                .body("find { it.id == " + id + " }.dataIncomplete", is(false));
    }

    @Test
    void legalTextVersionsArePlaceholderOrShortHash() {
        String[] saved = QuarkusTransaction.requiringNew().call(() -> {
            CompanyProfile company = TestCompanies.one();
            String[] old = {company.legalDatenschutz, company.legalWiderruf, company.legalAgb};
            company.legalDatenschutz = null;
            company.legalWiderruf = "  ";
            company.legalAgb = "Unsere AGB";
            return old;
        });
        try {
            long id = createId(token, "Versionen", "versionen@example.at");
            QuarkusTransaction.requiringNew().run(() -> {
                CustomerAuthorization record = CustomerAuthorization.find("kundeId", id).firstResult();
                assertEquals(LegalVersions.PLACEHOLDER, record.privacyVersion);
                assertEquals(LegalVersions.PLACEHOLDER, record.withdrawalVersion);
                assertTrue(record.termsVersion.matches("[0-9a-f]{12}"), record.termsVersion);
                assertEquals(LegalVersions.of("Unsere AGB"), record.termsVersion);
            });
        } finally {
            QuarkusTransaction.requiringNew().run(() -> {
                CompanyProfile company = TestCompanies.one();
                company.legalDatenschutz = saved[0];
                company.legalWiderruf = saved[1];
                company.legalAgb = saved[2];
            });
        }
    }

    @Test
    void shopCustomerHasNoDoi() {
        long id = QuarkusTransaction.requiringNew().call(() -> kundeService.createEntity(
                Partner.find("partnerNumber", "PARTNER-DEMO").firstResult(),
                new KundeRequest("Shopkunde", new AddressRequest("Weg", "1", "4020", "Linz", "Österreich"),
                        null, "shop@example.at", null),
                KundeOrigin.SHOP).id);
        QuarkusTransaction.requiringNew().run(() -> {
            Kunde kunde = Kunde.findById(id);
            assertNull(kunde.doiStatus);
            assertEquals(0, CustomerAuthorization.count("kundeId", id));
            assertEquals(0, CustomerDoiToken.count("kunde.id", id));
            assertEquals(0, CustomerEmail.count("kunde.id", id));
        });
    }

    @Test
    void partnerReadsConsentTextsOfOwnCompany() {
        String name = QuarkusTransaction.requiringNew().call(() -> TestCompanies.one().businessName);
        given().auth().oauth2(token).when().get("/api/partner/customers/consent-texts")
                .then().statusCode(200)
                .body("companyName", is(name))
                .body("authorizationText", is(LegalVersions.authorizationText(name)));
        given().auth().oauth2(tokens.tokenFor("company-demo", "company-demo"))
                .when().get("/api/partner/customers/consent-texts").then().statusCode(403);
    }
}
