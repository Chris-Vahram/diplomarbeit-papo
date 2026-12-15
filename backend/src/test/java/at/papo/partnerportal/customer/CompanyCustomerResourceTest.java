package at.papo.partnerportal.customer;

import at.papo.partnerportal.doi.CustomerDoiService;
import at.papo.partnerportal.doi.DoiTestSupport;
import at.papo.partnerportal.legal.OrderConfirmation;
import at.papo.partnerportal.mail.CustomerEmail;
import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.seed.DemoDataSeeder;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.OrderConfirmations;
import at.papo.partnerportal.support.TestCustomers;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Company end-customer overview, detail and edit (company-customer-management).
@QuarkusTest
class CompanyCustomerResourceTest {

    @Inject
    KeycloakTestTokens tokens;

    @Inject
    CustomerDoiService doiService;

    private String company;
    private String partner;

    @BeforeEach
    void setUp() {
        company = tokens.tokenFor("company-demo", "company-demo");
        partner = tokens.tokenFor("partner-demo", "partner-demo");
    }

    private static String editBody(String lastName, String email, String city, String phone) {
        return "{\"lastName\":\"" + lastName + "\",\"firstName\":\"Jürgen\",\"phone\":\"" + phone + "\","
                + "\"customerType\":\"PRIVAT\",\"salutation\":\"HERR\",\"language\":\"DE\","
                + "\"email\":\"" + email + "\","
                + "\"address\":{\"street\":\"Neue Gasse 7\",\"postalCode\":\"5020\",\"city\":\"" + city
                + "\",\"country\":\"AT\"}}";
    }

    private static void set(long id, java.util.function.Consumer<Kunde> change) {
        QuarkusTransaction.requiringNew().run(() -> change.accept(Kunde.findById(id)));
    }

    private static long shopCustomer(String lastName) {
        long id = TestCustomers.confirmed("PARTNER-DEMO", lastName, "shop-" + lastName + "@example.at");
        set(id, k -> {
            k.origin = KundeOrigin.SHOP;
            k.doiStatus = null;
            k.doiConfirmedAt = null;
        });
        return id;
    }

    private long confirmedViaPartner(String lastName, String email) {
        long id = DoiTestSupport.createId(partner, lastName, email);
        set(id, k -> {
            k.doiStatus = DoiStatus.BESTAETIGT;
            k.doiConfirmedAt = Instant.now();
        });
        return id;
    }

    // --- 1.1 overview ---

    @Test
    void companySeesCustomersOfAllItsPartners() {
        long portal = TestCustomers.confirmed("PARTNER-DEMO", "Uebersicht Portal", "portal@example.at");
        long shop = shopCustomer("UebersichtShop");
        long inactive = TestCustomers.confirmed("P-1003", "Uebersicht Inaktiv");
        long foreign = TestCustomers.confirmed("Z-0001", "Uebersicht Fremd");

        given().auth().oauth2(company).when().get("/api/company/customers").then().statusCode(200)
                .body("customer.id", hasItem((int) portal))
                .body("customer.id", hasItem((int) shop))
                .body("customer.id", hasItem((int) inactive))
                .body("customer.id", not(hasItem((int) foreign)))
                .body("find { it.customer.id == " + portal + " }.partnerName", is("Huemer GmbH"))
                .body("find { it.customer.id == " + portal + " }.partnerNumber", is("PARTNER-DEMO"))
                .body("find { it.customer.id == " + portal + " }.partnerActive", is(true))
                .body("find { it.customer.id == " + portal + " }.customer.address.city", is("Linz"))
                .body("find { it.customer.id == " + shop + " }.customer.origin", is("SHOP"))
                .body("find { it.customer.id == " + shop + " }.customer.doiStatus", nullValue())
                .body("find { it.customer.id == " + inactive + " }.partnerActive", is(false));
    }

    @Test
    void overviewShowsLastOrderDate() {
        long id = confirmedViaPartner("Uebersicht Bestellung", "ue-bestellung@example.at");
        order(id);

        given().auth().oauth2(company).when().get("/api/company/customers").then().statusCode(200)
                .body("find { it.customer.id == " + id + " }.customer.lastOrderDate", is(LocalDate.now().toString()));
    }

    @Test
    void secondCompanySeesOnlyItsOwnCustomers() {
        long own = TestCustomers.confirmed("PARTNER-DEMO", "Firma Eins Kunde");
        long foreign = TestCustomers.confirmed("Z-0001", "Firma Zwei Kunde");

        given().auth().oauth2(tokens.tokenFor("company-zwei", "company-zwei"))
                .when().get("/api/company/customers").then().statusCode(200)
                .body("customer.id", hasItem((int) foreign))
                .body("customer.id", not(hasItem((int) own)));
    }

    @Test
    void overviewRequiresCompanyRole() {
        given().auth().oauth2(partner).when().get("/api/company/customers").then().statusCode(403);
        given().when().get("/api/company/customers").then().statusCode(401);
    }

    // --- 1.3 detail ---

    @Test
    void detailShowsAuthorizationAndOrdersNewestFirst() {
        long id = confirmedViaPartner("Detail Kunde", "detail@example.at");
        long first = order(id);
        long second = order(id);

        given().auth().oauth2(company).when().get("/api/company/customers/" + id).then().statusCode(200)
                .body("customer.lastName", is("Detail Kunde"))
                .body("customer.doiStatus", is("BESTAETIGT"))
                .body("customer.doiConfirmedAt", notNullValue())
                .body("partnerName", is("Huemer GmbH"))
                .body("partnerNumber", is("PARTNER-DEMO"))
                .body("authorization.confirmedAt", notNullValue())
                .body("authorization.authorizationTextVersion", notNullValue())
                .body("authorization.privacyVersion", notNullValue())
                .body("orders.size()", is(2))
                .body("orders[0].id", is((int) second))
                .body("orders[1].id", is((int) first))
                .body("orders[0].status", is("SUBMITTED"))
                .body("orders[0].orderValue", notNullValue());
    }

    @Test
    void legacyAndShopCustomersHaveNoAuthorization() {
        long legacy = TestCustomers.confirmed("PARTNER-DEMO", "Detail Bestand");
        set(legacy, k -> k.doiLegacy = true);
        long shop = shopCustomer("DetailShop");

        given().auth().oauth2(company).when().get("/api/company/customers/" + legacy).then().statusCode(200)
                .body("customer.doiLegacy", is(true))
                .body("authorization", nullValue())
                .body("orders.size()", is(0));
        given().auth().oauth2(company).when().get("/api/company/customers/" + shop).then().statusCode(200)
                .body("authorization", nullValue());
    }

    @Test
    void foreignOrUnknownDetailIs404() {
        long foreign = TestCustomers.confirmed("Z-0001", "Detail Fremd");

        given().auth().oauth2(company).when().get("/api/company/customers/" + foreign).then().statusCode(404)
                .body("message", is("Kunde nicht gefunden."));
        given().auth().oauth2(company).when().get("/api/company/customers/999999").then().statusCode(404);
    }

    // --- 2.1 edit ---

    @Test
    void companyCorrectsAddressAndDoiStaysConfirmed() {
        long id = confirmedViaPartner("Edit Adresse", "edit-adresse@example.at");
        long orderId = order(id);

        given().auth().oauth2(company).contentType("application/json")
                .body(editBody("Edit Adresse", "edit-adresse@example.at", "Salzburg", "0662 123456"))
                .when().put("/api/company/customers/" + id).then().statusCode(200)
                .body("customer.address.city", is("Salzburg"))
                .body("customer.doiStatus", is("BESTAETIGT"));

        Kunde kunde = DoiTestSupport.kunde(id);
        assertEquals("Salzburg", kunde.address.city);
        assertEquals(DoiStatus.BESTAETIGT, kunde.doiStatus);
        // Existing orders keep the data stored at submission.
        String billingCity = QuarkusTransaction.requiringNew().call(() ->
                Order.<Order>findById(orderId).billingAddress.city);
        assertEquals("Linz", billingCity);
    }

    @Test
    void companyChangesEmailAndDoiRestarts() {
        long id = confirmedViaPartner("Edit Mail", "edit-mail-alt@example.at");
        int mailsBefore = DoiTestSupport.mails(id).size();

        given().auth().oauth2(company).contentType("application/json")
                .body(editBody("Edit Mail", "edit-mail-neu@example.at", "Linz", "0732 123456"))
                .when().put("/api/company/customers/" + id).then().statusCode(200)
                .body("customer.doiStatus", is("OFFEN"));

        assertEquals(DoiStatus.OFFEN, DoiTestSupport.kunde(id).doiStatus);
        List<CustomerEmail> newMails = DoiTestSupport.mails(id).subList(mailsBefore, DoiTestSupport.mails(id).size());
        assertTrue(newMails.stream().anyMatch(m -> m.type == CustomerEmail.Type.DOI_REQUEST
                && m.recipientRole == CustomerEmail.RecipientRole.CUSTOMER));
        assertTrue(newMails.stream().anyMatch(m -> m.type == CustomerEmail.Type.PARTNER_CUSTOMER_RECORDED
                && m.recipientRole == CustomerEmail.RecipientRole.PARTNER));
        Partner owner = QuarkusTransaction.requiringNew().call(() -> Kunde.<Kunde>findById(id).ownerPartner);
        assertEquals("PARTNER-DEMO", owner.partnerNumber);
    }

    @Test
    void missingMandatoryFieldIsRejected() {
        long id = confirmedViaPartner("Edit Pflicht", "edit-pflicht@example.at");

        given().auth().oauth2(company).contentType("application/json")
                .body(editBody("Edit Pflicht", "edit-pflicht@example.at", "Wels", " "))
                .when().put("/api/company/customers/" + id).then().statusCode(400)
                .body("message", is("Telefonnummer ist erforderlich."));

        assertEquals("Linz", DoiTestSupport.kunde(id).address.city);
    }

    @Test
    void expiredAndShopCustomersAreLocked() {
        long expired = TestCustomers.withStatus("PARTNER-DEMO", "Edit Abgelaufen", "abgelaufen@example.at",
                DoiStatus.ABGELAUFEN);
        long shop = shopCustomer("EditShop");

        given().auth().oauth2(company).contentType("application/json")
                .body(editBody("Edit Abgelaufen", "abgelaufen@example.at", "Linz", "0732 123456"))
                .when().put("/api/company/customers/" + expired).then().statusCode(409);
        given().auth().oauth2(company).contentType("application/json")
                .body(editBody("EditShop", "shop-EditShop@example.at", "Linz", "0732 123456"))
                .when().put("/api/company/customers/" + shop).then().statusCode(409)
                .body("message", is("Shop-Endkunden pflegen ihre Daten selbst."));
    }

    @Test
    void foreignCustomerAndPartnerRoleAreRejected() {
        long foreign = TestCustomers.confirmed("Z-0001", "Edit Fremd");
        long own = TestCustomers.confirmed("PARTNER-DEMO", "Edit Rolle");

        given().auth().oauth2(company).contentType("application/json")
                .body(editBody("Geaendert", "fremd@example.at", "Linz", "0732 123456"))
                .when().put("/api/company/customers/" + foreign).then().statusCode(404)
                .body("message", is("Kunde nicht gefunden."));
        assertEquals("Edit Fremd", DoiTestSupport.kunde(foreign).lastName);
        given().auth().oauth2(partner).contentType("application/json")
                .body(editBody("Edit Rolle", "rolle@example.at", "Linz", "0732 123456"))
                .when().put("/api/company/customers/" + own).then().statusCode(403);
    }

    @Test
    void partnerFieldInBodyDoesNotChangeOwner() {
        long id = TestCustomers.confirmed("PARTNER-DEMO", "Edit Besitzer", "besitzer@example.at");
        long otherPartner = QuarkusTransaction.requiringNew().call(() ->
                Partner.<Partner>find("partnerNumber", "P-1002").firstResult().id);
        String body = editBody("Edit Besitzer", "besitzer@example.at", "Linz", "0732 123456")
                .replaceFirst("\\{", "{\"ownerPartner\":{\"id\":" + otherPartner + "},\"partnerId\":" + otherPartner + ",");

        given().auth().oauth2(company).contentType("application/json").body(body)
                .when().put("/api/company/customers/" + id).then().statusCode(200)
                .body("partnerNumber", is("PARTNER-DEMO"));
        Partner owner = QuarkusTransaction.requiringNew().call(() -> Kunde.<Kunde>findById(id).ownerPartner);
        assertEquals("PARTNER-DEMO", owner.partnerNumber);
    }

    // --- 2.2 last change ---

    @Test
    void companyEditRecordsLastChange() {
        long id = TestCustomers.confirmed("PARTNER-DEMO", "Aenderung Firma", "aenderung-firma@example.at");

        given().auth().oauth2(company).contentType("application/json")
                .body(editBody("Aenderung Firma", "aenderung-firma@example.at", "Linz", "0732 123456"))
                .when().put("/api/company/customers/" + id).then().statusCode(200)
                .body("customer.lastChangedByRole", is("COMPANY"))
                .body("lastChangedBySubject", is(DemoDataSeeder.COMPANY_DEMO_SUBJECT));

        Kunde kunde = DoiTestSupport.kunde(id);
        assertNotNull(kunde.lastChangedAt);
        assertEquals(OrderConfirmation.ActorRole.COMPANY, kunde.lastChangedByRole);
        assertEquals(DemoDataSeeder.COMPANY_DEMO_SUBJECT, kunde.lastChangedBySubject);

        // The partner sees time and role, never the subject.
        given().auth().oauth2(partner).when().get("/api/partner/customers").then().statusCode(200)
                .body("find { it.id == " + id + " }.lastChangedByRole", is("COMPANY"))
                .body("find { it.id == " + id + " }.lastChangedAt", notNullValue())
                .body("find { it.id == " + id + " }.containsKey('lastChangedBySubject')", is(false));

        // A later partner edit overwrites the marker.
        given().auth().oauth2(partner).contentType("application/json")
                .body(editBody("Aenderung Firma", "aenderung-firma@example.at", "Linz", "0732 123456"))
                .when().put("/api/partner/customers/" + id).then().statusCode(200)
                .body("lastChangedByRole", is("PARTNER"));
        assertEquals(DemoDataSeeder.PARTNER_DEMO_SUBJECT, DoiTestSupport.kunde(id).lastChangedBySubject);
    }

    @Test
    void lifecycleStepsDoNotTouchLastChange() {
        long id = DoiTestSupport.createId(partner, "Aenderung Ablauf", "aenderung-ablauf@example.at");
        assertNull(DoiTestSupport.kunde(id).lastChangedAt);

        // DOI confirmation
        String link = DoiTestSupport.pendingLink(id);
        given().contentType("application/json").body("{\"token\":\"" + link + "\"}")
                .when().post("/api/public/doi/confirm").then().statusCode(200);
        assertEquals(DoiStatus.BESTAETIGT, DoiTestSupport.kunde(id).doiStatus);
        assertNull(DoiTestSupport.kunde(id).lastChangedAt);

        // Expiry (partial deletion) and reminder
        set(id, k -> {
            k.doiStatus = DoiStatus.OFFEN;
            k.doiDeadline = Instant.now().minus(1, ChronoUnit.HOURS);
        });
        doiService.expire(id);
        assertEquals(DoiStatus.ABGELAUFEN, DoiTestSupport.kunde(id).doiStatus);
        given().auth().oauth2(partner).when().post("/api/partner/customers/" + id + "/reminder")
                .then().statusCode(200);
        Kunde kunde = DoiTestSupport.kunde(id);
        assertNull(kunde.lastChangedAt);
        assertNull(kunde.lastChangedByRole);
        assertNull(kunde.lastChangedBySubject);
    }

    private long order(long kundeId) {
        long productId = QuarkusTransaction.requiringNew().call(() ->
                Product.<Product>find("name", "Akkuschrauber 18V Set").firstResult().id);
        Number id = given().auth().oauth2(partner).contentType("application/json")
                .body(OrderConfirmations.confirm(partner, "{\"kundeId\":" + kundeId
                        + ",\"items\":[{\"productId\":" + productId + ",\"quantity\":1}]}"))
                .when().post("/api/partner/orders").then().statusCode(200).extract().path("id");
        return id.longValue();
    }
}
