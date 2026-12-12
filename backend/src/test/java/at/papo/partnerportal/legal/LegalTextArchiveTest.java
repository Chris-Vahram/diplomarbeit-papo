package at.papo.partnerportal.legal;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.business.LegalText;
import at.papo.partnerportal.doi.LegalVersions;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.TestCompanies;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

// legal-text-versions spec "Immutable legal text versions" (task 1.1).
@QuarkusTest
class LegalTextArchiveTest {

    @Inject
    KeycloakTestTokens tokens;

    @Inject
    LegalTextArchive archive;

    static long count(LegalText kind, String version) {
        return QuarkusTransaction.requiringNew().call(() ->
                LegalTextVersion.count("kind = ?1 and version = ?2", kind, version));
    }

    static LegalTextVersion find(LegalText kind, String version) {
        return QuarkusTransaction.requiringNew().call(() -> LegalTextVersion.<LegalTextVersion>find(
                "kind = ?1 and version = ?2", kind, version).firstResult());
    }

    private void saveTexts(String company, String agb, String widerruf) {
        given().auth().oauth2(company).contentType("application/json")
                .body(Map.of("agb", agb, "widerruf", widerruf))
                .when().put("/api/company/profile/legal-texts")
                .then().statusCode(200);
    }

    private static String[] saved() {
        return QuarkusTransaction.requiringNew().call(() -> {
            CompanyProfile one = TestCompanies.one();
            return new String[] {one.legalImpressum, one.legalAgb, one.legalDatenschutz, one.legalWiderruf};
        });
    }

    private static void restore(String[] texts) {
        QuarkusTransaction.requiringNew().run(() -> {
            CompanyProfile one = TestCompanies.one();
            one.legalImpressum = texts[0];
            one.legalAgb = texts[1];
            one.legalDatenschutz = texts[2];
            one.legalWiderruf = texts[3];
        });
    }

    @Test
    void savingAChangedTextStoresANewVersionAndKeepsTheOldOne() {
        String company = tokens.tokenFor("company-demo", "company-demo");
        String[] before = saved();
        try {
            String first = "AGB Fassung eins " + UUID.randomUUID();
            String second = "AGB Fassung zwei " + UUID.randomUUID();
            String widerruf = "Widerruf " + UUID.randomUUID();
            saveTexts(company, first, widerruf);
            saveTexts(company, second, widerruf);

            LegalTextVersion old = find(LegalText.AGB, LegalVersions.of(first));
            assertNotNull(old);
            assertEquals(first, old.text);
            assertNotNull(old.firstSeenAt);
            assertEquals(second, find(LegalText.AGB, LegalVersions.of(second)).text);
            assertEquals(widerruf, find(LegalText.WIDERRUF, LegalVersions.of(widerruf)).text);

            // Saving the same text again changes nothing.
            saveTexts(company, second, widerruf);
            assertEquals(1, count(LegalText.AGB, LegalVersions.of(second)));
            assertEquals(1, count(LegalText.WIDERRUF, LegalVersions.of(widerruf)));
            assertEquals(old.firstSeenAt, find(LegalText.AGB, LegalVersions.of(first)).firstSeenAt);
        } finally {
            restore(before);
        }
    }

    @Test
    void startupMigrationStoresTheCurrentTextsOfAllCompaniesOnce() {
        String[] before = saved();
        String twoAgbBefore = QuarkusTransaction.requiringNew().call(() -> TestCompanies.two().legalAgb);
        String one = "Datenschutz eins " + UUID.randomUUID();
        String two = "AGB zwei " + UUID.randomUUID();
        try {
            // Texts written directly, as they existed before this change.
            QuarkusTransaction.requiringNew().run(() -> {
                TestCompanies.one().legalDatenschutz = one;
                TestCompanies.two().legalAgb = two;
            });
            archive.migrate();
            archive.migrate();

            assertEquals(1, count(LegalText.DATENSCHUTZ, LegalVersions.of(one)));
            assertEquals(1, count(LegalText.AGB, LegalVersions.of(two)));
        } finally {
            restore(before);
            QuarkusTransaction.requiringNew().run(() -> TestCompanies.two().legalAgb = twoAgbBefore);
        }
    }

    @Test
    void missingTextsStoreNothing() {
        String company = tokens.tokenFor("company-demo", "company-demo");
        String[] before = saved();
        try {
            saveTexts(company, "", "");
            archive.migrate();
            QuarkusTransaction.requiringNew().run(() ->
                    assertEquals(0, LegalTextVersion.count("version", LegalVersions.PLACEHOLDER)));
        } finally {
            restore(before);
        }
    }
}
