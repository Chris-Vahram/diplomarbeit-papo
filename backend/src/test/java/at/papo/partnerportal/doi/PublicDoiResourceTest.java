package at.papo.partnerportal.doi;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.customer.DoiStatus;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.mail.CustomerEmail;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.TestCompanies;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import static at.papo.partnerportal.doi.DoiTestSupport.createId;
import static at.papo.partnerportal.doi.DoiTestSupport.issueToken;
import static at.papo.partnerportal.doi.DoiTestSupport.kunde;
import static at.papo.partnerportal.doi.DoiTestSupport.pendingLink;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

// customer-double-opt-in spec "Public confirmation page" (task 4.1). Reachability with the shop
// kill switch off: PublicShopSwitchOffTest.
@QuarkusTest
class PublicDoiResourceTest {

    static final String INVALID = "Dieser Link ist ungültig oder abgelaufen.";

    @Inject
    KeycloakTestTokens tokens;

    String partnerToken;

    @BeforeEach
    void setUp() {
        partnerToken = tokens.tokenFor("partner-demo", "partner-demo");
    }

    static io.restassured.response.Response post(String action, String token) {
        return given().contentType("application/json").body(Map.of("token", token))
                .when().post("/api/public/doi/" + action);
    }

    @Test
    void previewShowsCompanyPartnerAndPrivacyWithoutChangingAnything() {
        String saved = QuarkusTransaction.requiringNew().call(() -> {
            CompanyProfile company = TestCompanies.one();
            String old = company.legalDatenschutz;
            company.legalDatenschutz = "Wir schützen Ihre Daten.";
            return old;
        });
        try {
            long id = createId(partnerToken, "Vorschau", "vorschau@example.at");
            String link = pendingLink(id);
            post("preview", link).then().statusCode(200)
                    .body("companyName", is(QuarkusTransaction.requiringNew().call(() -> TestCompanies.one().businessName)))
                    .body("partnerName", is("Huemer GmbH"))
                    .body("privacyText", is("Wir schützen Ihre Daten."))
                    .body("size()", is(3));
            assertEquals(DoiStatus.OFFEN, kunde(id).doiStatus);
            QuarkusTransaction.requiringNew().run(() ->
                    assertEquals(0, CustomerDoiToken.count("kunde.id = ?1 and usedAt is not null", id)));
        } finally {
            QuarkusTransaction.requiringNew().run(() -> TestCompanies.one().legalDatenschutz = saved);
        }
    }

    @Test
    void confirmSetsConfirmedAndUsesTheToken() {
        long id = createId(partnerToken, "Bestätigt", "bestaetigt@example.at");
        String link = pendingLink(id);

        post("confirm", link).then().statusCode(200);

        Kunde kunde = kunde(id);
        assertEquals(DoiStatus.BESTAETIGT, kunde.doiStatus);
        assertNotNull(kunde.doiConfirmedAt);
        QuarkusTransaction.requiringNew().run(() -> {
            assertEquals(0, CustomerDoiToken.count("kunde.id = ?1 and usedAt is null", id));
            // An initial confirmation needs no partner mail.
            assertEquals(0, CustomerEmail.count("kunde.id = ?1 and type = ?2", id,
                    CustomerEmail.Type.PARTNER_CUSTOMER_CONFIRMED));
        });
        post("confirm", link).then().statusCode(404).body("message", is(INVALID));
        post("preview", link).then().statusCode(404).body("message", is(INVALID));
    }

    @Test
    void unknownUsedAndExpiredLinksGetTheSameNeutralAnswer() {
        long id = createId(partnerToken, "Abgelaufen Link", "abgelaufen-link@example.at");
        String expired = issueToken(id, CustomerDoiToken.Kind.INITIAL, Instant.now().minus(1, ChronoUnit.MINUTES));

        for (String token : new String[] {"unbekannt", expired, ""}) {
            for (String action : new String[] {"preview", "confirm"}) {
                post(action, token).then().statusCode(404)
                        .body("message", is(INVALID))
                        .body("size()", is(1));
            }
        }
        given().contentType("application/json").body("{}").when().post("/api/public/doi/confirm")
                .then().statusCode(404).body("message", is(INVALID));
        assertEquals(DoiStatus.OFFEN, kunde(id).doiStatus);
    }

    @Test
    void confirmationAfterReminderNotifiesThePartner() {
        long id = createId(partnerToken, "Nach Reminder", "nach-reminder@example.at");
        QuarkusTransaction.requiringNew().run(() -> {
            Kunde kunde = Kunde.findById(id);
            kunde.doiStatus = DoiStatus.ABGELAUFEN;
            kunde.doiExpiredAt = Instant.now();
            kunde.address = null;
        });
        String link = issueToken(id, CustomerDoiToken.Kind.REMINDER, Instant.now().plus(7, ChronoUnit.DAYS));

        post("confirm", link).then().statusCode(200);

        Kunde kunde = kunde(id);
        assertEquals(DoiStatus.BESTAETIGT, kunde.doiStatus);
        assertNull(kunde.address);
        QuarkusTransaction.requiringNew().run(() -> assertEquals(1, CustomerEmail.count(
                "kunde.id = ?1 and type = ?2", id, CustomerEmail.Type.PARTNER_CUSTOMER_CONFIRMED)));
        given().auth().oauth2(partnerToken).when().get("/api/partner/customers")
                .then().statusCode(200)
                .body("find { it.id == " + id + " }.dataIncomplete", is(true));
    }
}
