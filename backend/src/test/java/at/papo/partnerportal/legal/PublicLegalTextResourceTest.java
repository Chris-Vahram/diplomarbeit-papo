package at.papo.partnerportal.legal;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.doi.LegalVersions;
import at.papo.partnerportal.support.TestCompanies;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

// legal-text-versions spec "Public legal text page per version" (task 1.3). Reachability with the
// shop kill switch off: PublicShopSwitchOffTest.
@QuarkusTest
class PublicLegalTextResourceTest {

    static final String NOT_FOUND = "Diese Fassung wurde nicht gefunden.";

    @Inject
    LegalTextArchive archive;

    @Test
    void storedVersionIsServedWithoutLoginAndStaysAfterAChange() {
        String saved = QuarkusTransaction.requiringNew().call(() -> TestCompanies.one().legalAgb);
        String first = "# AGB\n\nFassung eins " + UUID.randomUUID();
        try {
            QuarkusTransaction.requiringNew().run(() -> {
                CompanyProfile one = TestCompanies.one();
                one.legalAgb = first;
                archive.storeCurrent(one);
                one.legalAgb = "Neue AGB " + UUID.randomUUID();
                archive.storeCurrent(one);
            });
            given().when().get("/api/public/legal-texts/agb/" + LegalVersions.of(first))
                    .then().statusCode(200)
                    .header("X-Robots-Tag", "noindex")
                    .body("kind", is("agb"))
                    .body("title", is("AGB"))
                    .body("version", is(LegalVersions.of(first)))
                    .body("text", is(first))
                    .body("placeholder", is(false))
                    .body("firstSeenAt", notNullValue());
        } finally {
            QuarkusTransaction.requiringNew().run(() -> TestCompanies.one().legalAgb = saved);
        }
    }

    @Test
    void unknownCombinationsAnswer404() {
        given().when().get("/api/public/legal-texts/agb/000000000000")
                .then().statusCode(404).body("message", is(NOT_FOUND));
        given().when().get("/api/public/legal-texts/impressum/000000000000")
                .then().statusCode(404).body("message", is(NOT_FOUND));
        given().when().get("/api/public/legal-texts/agb/NICHT-GUELTIG")
                .then().statusCode(404).body("message", is(NOT_FOUND));
    }

    @Test
    void placeholderVersionIsFlagged() {
        given().when().get("/api/public/legal-texts/widerruf/" + LegalVersions.PLACEHOLDER)
                .then().statusCode(200)
                .body("title", is("Widerrufsbelehrung"))
                .body("placeholder", is(true))
                .body("text", nullValue())
                .body("firstSeenAt", nullValue());
    }

    @Test
    void rateLimitApplies() {
        String ip = "203.0.113.91";
        for (int i = 0; i < 60; i++) {
            given().header("X-Forwarded-For", ip)
                    .when().get("/api/public/legal-texts/agb/000000000000").then().statusCode(404);
        }
        given().header("X-Forwarded-For", ip)
                .when().get("/api/public/legal-texts/agb/000000000000")
                .then().statusCode(429);
    }
}
