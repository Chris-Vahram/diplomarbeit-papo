package at.papo.partnerportal.shop;

import at.papo.partnerportal.business.BusinessTaxIdentifier;
import at.papo.partnerportal.business.BusinessTaxIdentifierType;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.enablement.ProductEnablement;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.TestCompanies;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// shop-change-review spec: review requirement, submission, replacement, withdrawal, full review,
// approval and rejection, tenant isolation and audit log.
@QuarkusTest
class ShopReviewServiceTest {

    @Inject
    ShopReviewService reviewService;

    @Inject
    ShopEditorService editorService;

    @Inject
    ShopPageService pageService;

    @Inject
    PartnerShopService shopService;

    @Inject
    KeycloakTestTokens tokens;

    @AfterEach
    void resetPolicy() {
        TestPermissionPolicy.freeFields = Set.of();
    }

    private String company() {
        return tokens.tokenFor("company-demo", "company-demo");
    }

    private static <T> T tx(Callable<T> action) {
        return QuarkusTransaction.requiringNew().call(action);
    }

    private static Partner partner(long id) {
        return Partner.findById(id);
    }

    private static PartnerShop shop(long partnerId) {
        return PartnerShop.<PartnerShop>find("partner.id", partnerId).firstResult();
    }

    private long createPartner(String name) {
        return tx(() -> {
            Partner partner = new Partner();
            partner.company = TestCompanies.one();
            partner.partnerNumber = "REV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            partner.companyName = name + " " + partner.partnerNumber;
            partner.commissionPercent = new BigDecimal("10.00");
            partner.address = new Address("Teststraße 1", "4020", "Linz", "Österreich");
            partner.taxIdentifier = new BusinessTaxIdentifier("AT", BusinessTaxIdentifierType.VAT_ID, "ATU12345675");
            partner.persist();
            ProductEnablement enablement = new ProductEnablement();
            enablement.partner = partner;
            enablement.product = Product.find("name", "Kabeltrommel 25m").firstResult();
            enablement.persist();
            shopService.enableInTransaction(partner.id, null, "test");
            return partner.id;
        });
    }

    private long releasedPartner(String name) {
        long partnerId = createPartner(name);
        TestShops.release(partnerId);
        return partnerId;
    }

    private void setPrimary(long partnerId, String colour) {
        ShopThemeDto theme = tx(() -> editorService.theme(partner(partnerId)));
        ObjectNode draft = theme.draft().deepCopy();
        ((ObjectNode) draft.get("colors")).put("primary", colour);
        tx(() -> editorService.saveThemeDraft(partner(partnerId), new ShopEditorRequests.ThemeDraft(draft, theme.version())));
    }

    private void renameArticles(long partnerId, String name) {
        ShopPageDto page = tx(() -> editorService.pages(partner(partnerId)).pages().stream()
                .filter(candidate -> candidate.segment().equals("artikel")).findFirst().orElseThrow());
        tx(() -> editorService.updateSettings(partner(partnerId), page.id(),
                new ShopEditorRequests.PageSettings(name, null, null, null, page.version())));
    }

    private ShopReviewDtos.PublishResult publish(long partnerId) {
        long revision = tx(() -> editorService.pages(partner(partnerId)).draftRevision());
        return tx(() -> reviewService.publish(partner(partnerId), revision, "partner-login"));
    }

    private String live(long partnerId) {
        return tx(() -> ShopSnapshot.of(shop(partnerId), ShopSnapshot.Kind.LIVE).orElseThrow().content);
    }

    private static String rejection(Callable<?> action) {
        RuntimeException thrown = assertThrows(RuntimeException.class, () -> tx(action));
        for (Throwable cause = thrown; cause != null; cause = cause.getCause()) {
            if (cause instanceof ApiException api) {
                return api.getMessage();
            }
        }
        throw new AssertionError("Expected ApiException", thrown);
    }

    private List<String> events(long partnerId) {
        return tx(() -> reviewService.history(shop(partnerId)).stream().map(ShopReviewDtos.Event::type).toList());
    }

    private String reviewPath(long reviewId) {
        return "/api/company/shop-reviews/" + reviewId;
    }

    @Test
    void firstSubmissionIsFullReviewAndApprovalReleases() {
        long partnerId = createPartner("Erstprüfung");
        ShopReviewDtos.PublishPreview preview = tx(() -> reviewService.preview(partner(partnerId)));
        assertEquals("submit", preview.result());
        assertTrue(preview.fullReview());

        // No change compared to the initial state is still a valid full-review submission.
        assertEquals("submitted", publish(partnerId).result());
        String shopPath = "/api/company/partners/" + partnerId + "/shop";
        given().auth().oauth2(company()).when().get(shopPath).then().statusCode(200)
                .body("status", is("IN_REVIEW"))
                .body("submission.fullReview", is(true))
                .body("submission.submittedAt", notNullValue());

        long[] review = TestShops.openReview(partnerId);
        given().auth().oauth2(company()).when().get("/api/company/shop-reviews").then().statusCode(200)
                .body("find { it.id == " + review[0] + " }.fullReview", is(true))
                .body("find { it.id == " + review[0] + " }.workingDaysWaiting", is(0));
        given().auth().oauth2(company()).when().get(reviewPath(review[0])).then().statusCode(200)
                .body("snapshotId", is((int) review[1]))
                .body("before", nullValue())
                .body("after.state.pages", notNullValue())
                .body("settingsChanged", is(false));
        given().auth().oauth2(company()).contentType(ContentType.JSON).body(Map.of("snapshotId", review[1]))
                .when().post(reviewPath(review[0]) + "/approve").then().statusCode(204);

        given().auth().oauth2(company()).when().get(shopPath).then().statusCode(200)
                .body("status", is("ONLINE"))
                .body("submission", nullValue());
        assertEquals(List.of("APPROVED", "SUBMITTED"), events(partnerId));
        given().auth().oauth2(company()).when().get(shopPath + "/history").then().statusCode(200)
                .body("[0].type", is("APPROVED"))
                .body("[0].actor", is("company-demo"))
                .body("[1].type", is("SUBMITTED"))
                .body("[1].actor", is("partner-login"));
    }

    @Test
    void everyChangeIsReviewedWithTheInterimPolicy() {
        long partnerId = releasedPartner("Zwischenstand");
        String before = live(partnerId);
        setPrimary(partnerId, "#2A2A6A");
        assertEquals("submit", tx(() -> reviewService.preview(partner(partnerId))).result());
        assertEquals("submitted", publish(partnerId).result());
        assertEquals(before, live(partnerId));
        ShopReviewDtos.Submission submission = tx(() -> reviewService.submission(shop(partnerId)));
        assertEquals(false, submission.fullReview());
        // Online shop with pending change: status stays online, the marker comes from the overview.
        given().auth().oauth2(company()).when().get("/api/company/shops").then().statusCode(200)
                .body("find { it.partnerId == " + partnerId + " }.status", is("ONLINE"))
                .body("find { it.partnerId == " + partnerId + " }.pendingReview", is(true));
    }

    @Test
    void freeChangeGoesLiveAndMixedChangeWaitsAsAWhole() {
        TestPermissionPolicy.freeFields = Set.of("colors.primary");
        long partnerId = releasedPartner("Frei");
        setPrimary(partnerId, "#2A2A6A");
        assertEquals("publish", tx(() -> reviewService.preview(partner(partnerId))).result());
        ShopReviewDtos.PublishResult published = publish(partnerId);
        assertEquals("published", published.result());
        assertTrue(live(partnerId).contains("#2A2A6A"));
        assertEquals("PUBLISHED", events(partnerId).get(0));

        String before = live(partnerId);
        setPrimary(partnerId, "#0A5C36");
        renameArticles(partnerId, "Sortiment");
        assertEquals("submitted", publish(partnerId).result());
        assertEquals(before, live(partnerId));

        // While a submission is open, even a free change becomes a new submission.
        long[] first = TestShops.openReview(partnerId);
        renameArticles(partnerId, "Artikel");
        setPrimary(partnerId, "#2A2A6A");
        setPrimary(partnerId, "#1A1A5A");
        ShopReviewDtos.PublishResult replaced = publish(partnerId);
        assertEquals("submitted", replaced.result());
        assertEquals(first[0], replaced.reviewId());
        assertEquals(before, live(partnerId));
    }

    @Test
    void replacementKeepsFirstSubmissionAndOldSnapshotCannotBeApproved() {
        long partnerId = releasedPartner("Ersetzen");
        setPrimary(partnerId, "#2A2A6A");
        publish(partnerId);
        long[] first = TestShops.openReview(partnerId);
        ShopReviewCycle cycle = tx(() -> ShopReviewCycle.findById(first[0]));

        assertEquals(ShopReviewService.ALREADY_SUBMITTED, rejection(() -> {
            reviewService.publish(partner(partnerId), editorService.pages(partner(partnerId)).draftRevision(), "x");
            return null;
        }));

        setPrimary(partnerId, "#0A5C36");
        publish(partnerId);
        long[] second = TestShops.openReview(partnerId);
        assertEquals(first[0], second[0]);
        assertNotEquals(first[1], second[1]);
        ShopReviewCycle replaced = tx(() -> ShopReviewCycle.findById(first[0]));
        assertEquals(cycle.firstSubmittedAt, replaced.firstSubmittedAt);
        assertTrue(replaced.lastSubmittedAt.isAfter(cycle.lastSubmittedAt)
                || replaced.lastSubmittedAt.equals(cycle.lastSubmittedAt));
        assertEquals(1L, tx(() -> ShopSnapshot.count("shop = ?1 and kind = ?2", shop(partnerId),
                ShopSnapshot.Kind.SUBMITTED)));

        given().auth().oauth2(company()).contentType(ContentType.JSON).body(Map.of("snapshotId", first[1]))
                .when().post(reviewPath(first[0]) + "/approve").then().statusCode(409)
                .body("message", is(ShopReviewService.REPLACED));
        given().auth().oauth2(company()).contentType(ContentType.JSON).body(Map.of("snapshotId", second[1]))
                .when().post(reviewPath(first[0]) + "/approve").then().statusCode(204);
        assertTrue(live(partnerId).contains("#0A5C36"));
        assertEquals(List.of("APPROVED", "REPLACED", "SUBMITTED"), events(partnerId).subList(0, 3));
    }

    @Test
    void editingDuringReviewKeepsTheSubmittedSnapshot() {
        long partnerId = releasedPartner("Weiterarbeiten");
        setPrimary(partnerId, "#2A2A6A");
        publish(partnerId);
        setPrimary(partnerId, "#0A5C36");
        long[] review = TestShops.openReview(partnerId);
        String submitted = tx(() -> ShopSnapshot.<ShopSnapshot>findById(review[1]).content);
        assertTrue(submitted.contains("#2A2A6A"));
        TestShops.approveOpen(partnerId);
        assertTrue(live(partnerId).contains("#2A2A6A"));
        // The draft keeps the newer edit.
        assertTrue(tx(() -> pageService.draftState(shop(partnerId)).json().toString()).contains("#0A5C36"));
    }

    @Test
    void withdrawalEmptiesTheQueueAndLeavesEverythingElse() {
        long partnerId = releasedPartner("Zurückziehen");
        String before = live(partnerId);
        setPrimary(partnerId, "#2A2A6A");
        publish(partnerId);
        long[] review = TestShops.openReview(partnerId);
        tx(() -> {
            reviewService.withdraw(partner(partnerId), "partner-login");
            return null;
        });
        given().auth().oauth2(company()).when().get("/api/company/shop-reviews").then().statusCode(200)
                .body("id", not(hasItem((int) review[0])));
        given().auth().oauth2(company()).when().get(reviewPath(review[0])).then().statusCode(404);
        assertEquals(before, live(partnerId));
        assertTrue(tx(() -> pageService.draftState(shop(partnerId)).json().toString()).contains("#2A2A6A"));
        assertEquals("WITHDRAWN", events(partnerId).get(0));
        assertEquals(ShopReviewService.NO_SUBMISSION, rejection(() -> {
            reviewService.withdraw(partner(partnerId), "partner-login");
            return null;
        }));
    }

    @Test
    void rejectionNeedsReasonAndPartnerSeesReasonAndChanges() {
        long partnerId = releasedPartner("Ablehnen");
        String before = live(partnerId);
        setPrimary(partnerId, "#2A2A6A");
        publish(partnerId);
        long[] review = TestShops.openReview(partnerId);

        given().auth().oauth2(company()).contentType(ContentType.JSON)
                .body(Map.of("snapshotId", review[1], "reason", "Zu kurz"))
                .when().post(reviewPath(review[0]) + "/reject").then().statusCode(400)
                .body("message", is(ShopReviewService.REASON));
        given().auth().oauth2(company()).contentType(ContentType.JSON)
                .body(Map.of("snapshotId", review[1], "reason", "Bitte das Foto mit Personen entfernen."))
                .when().post(reviewPath(review[0]) + "/reject").then().statusCode(204);

        assertEquals(before, live(partnerId));
        given().auth().oauth2(company()).when().get("/api/company/partners/" + partnerId + "/shop").then()
                .statusCode(200)
                .body("submission", nullValue())
                .body("lastRejection.reason", is("Bitte das Foto mit Personen entfernen."))
                .body("lastRejection.changes", contains("Design: Hauptfarbe geändert"));
        given().auth().oauth2(company()).when().get("/api/company/partners/" + partnerId + "/shop/history").then()
                .statusCode(200)
                .body("[0].type", is("REJECTED"))
                .body("[0].reason", is("Bitte das Foto mit Personen entfernen."));

        // The next submission hides the rejection.
        publish(partnerId);
        assertEquals(null, tx(() -> reviewService.lastRejection(shop(partnerId))));
    }

    @Test
    void afterTakedownOnlyAFullReviewBringsTheShopBack() {
        long partnerId = releasedPartner("Sperre");
        String shopPath = "/api/company/partners/" + partnerId + "/shop";
        given().auth().oauth2(company()).contentType(ContentType.JSON)
                .body(Map.of("reason", "Preise auf der Startseite veraltet."))
                .when().post(shopPath + "/takedown").then().statusCode(200).body("status", is("OFFLINE_COMPANY"));

        ShopReviewDtos.PublishPreview preview = tx(() -> reviewService.preview(partner(partnerId)));
        assertEquals("submit", preview.result());
        assertTrue(preview.fullReview());
        publish(partnerId);
        long[] review = TestShops.openReview(partnerId);
        given().auth().oauth2(company()).when().get(reviewPath(review[0])).then().statusCode(200)
                .body("fullReview", is(true));
        given().auth().oauth2(company()).contentType(ContentType.JSON).body(Map.of("snapshotId", review[1]))
                .when().post(reviewPath(review[0]) + "/approve").then().statusCode(204);
        given().auth().oauth2(company()).when().get(shopPath).then().statusCode(200)
                .body("status", is("ONLINE"))
                .body("offlineReason", nullValue());
    }

    @Test
    void reviewsOfAnotherCompanyStayInvisible() {
        long partnerId = createPartner("Mandant");
        publish(partnerId);
        long[] review = TestShops.openReview(partnerId);
        String zwei = tokens.tokenFor("company-zwei", "company-zwei");
        given().auth().oauth2(zwei).when().get("/api/company/shop-reviews").then().statusCode(200)
                .body("id", not(hasItem((int) review[0])));
        given().auth().oauth2(zwei).when().get(reviewPath(review[0])).then().statusCode(404);
        given().auth().oauth2(zwei).contentType(ContentType.JSON).body(Map.of("snapshotId", review[1]))
                .when().post(reviewPath(review[0]) + "/approve").then().statusCode(404);
        given().auth().oauth2(zwei).when().get(reviewPath(review[0]) + "/assets/1").then().statusCode(404);
        long count = given().auth().oauth2(company()).when().get("/api/company/shop-reviews/count")
                .then().statusCode(200).extract().as(Long.class);
        assertTrue(count >= 1);
        given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo"))
                .when().get("/api/company/shop-reviews").then().statusCode(403);
        assertNotNull(tx(() -> reviewService.submission(shop(partnerId))));
    }

    @Test
    void revokingTheShopWithdrawsTheOpenSubmission() {
        long partnerId = createPartner("Entzug");
        assertEquals("submitted", publish(partnerId).result());
        long[] review = TestShops.openReview(partnerId);

        given().auth().oauth2(company()).when().post("/api/company/partners/" + partnerId + "/shop/revoke")
                .then().statusCode(200);
        assertTrue(events(partnerId).contains("WITHDRAWN"));
        assertEquals(0L, (long) tx(() -> ShopSnapshot.count("shop = ?1 and kind = ?2", shop(partnerId),
                ShopSnapshot.Kind.SUBMITTED)));
        given().auth().oauth2(company()).contentType(ContentType.JSON).body(Map.of("snapshotId", review[1]))
                .when().post(reviewPath(review[0]) + "/approve").then().statusCode(404);

        // Enabled again: no old submission in the queue, the partner submits anew.
        QuarkusTransaction.requiringNew().run(() -> shopService.enableInTransaction(partnerId, null, "test"));
        given().auth().oauth2(company()).when().get("/api/company/partners/" + partnerId + "/shop")
                .then().statusCode(200)
                .body("status", is("NOT_RELEASED"))
                .body("submission", nullValue());
        given().auth().oauth2(company()).when().get("/api/company/shop-reviews").then().statusCode(200)
                .body("id", not(hasItem((int) review[0])));
    }

    private void editHero(long partnerId, long pageId, java.util.function.Consumer<ObjectNode> change) {
        ShopPageDetailDto page = tx(() -> editorService.page(partner(partnerId), pageId));
        ObjectNode content = page.draft().deepCopy();
        change.accept((ObjectNode) content.get("blocks").get(0).get("config"));
        tx(() -> editorService.saveDraft(partner(partnerId), pageId,
                new ShopEditorRequests.Draft(content, page.page().version())));
    }

    @Test
    void anExactDifferenceTheChangeListIgnoresCanStillBePublished() {
        long partnerId = releasedPartner("Leertext");
        long homeId = tx(() -> editorService.pages(partner(partnerId)).pages().get(0).id());
        // The live hero has no "alt" text ...
        editHero(partnerId, homeId, config -> config.remove("alt"));
        if (publish(partnerId).result().equals("submitted")) {
            TestShops.approveOpen(partnerId);
        }
        // ... and the draft now has an empty one.
        editHero(partnerId, homeId, config -> config.put("alt", ""));

        ShopReviewDtos.PublishPreview preview = tx(() -> reviewService.preview(partner(partnerId)));
        assertTrue(preview.changes().isEmpty());
        assertEquals(false, preview.noChanges());
        // Nothing the company would review: it goes live, and the draft is no longer "changed".
        assertEquals("published", publish(partnerId).result());
        given().auth().oauth2(company()).when().get("/api/company/partners/" + partnerId + "/shop")
                .then().statusCode(200).body("draftChanged", is(false));
    }
}
