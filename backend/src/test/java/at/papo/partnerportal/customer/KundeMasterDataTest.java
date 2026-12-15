package at.papo.partnerportal.customer;

import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.support.KeycloakTestTokens;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

// customer-management master data (add-customer-master-data D3, D6).
@QuarkusTest
class KundeMasterDataTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Inject
    KeycloakTestTokens tokens;

    private static Map<String, Object> address(String city, String postalCode, String country) {
        Map<String, Object> address = new HashMap<>();
        address.put("street", "Hauptplatz 1");
        address.put("postalCode", postalCode);
        address.put("city", city);
        address.put("country", country);
        return address;
    }

    private static Map<String, Object> privateCustomer(String lastName) {
        Map<String, Object> body = new HashMap<>();
        body.put("customerType", "PRIVAT");
        body.put("salutation", "FRAU");
        body.put("firstName", "Anna");
        body.put("lastName", lastName);
        body.put("email", "anna@example.at");
        body.put("phone", "+43 732 123456");
        body.put("language", "DE");
        body.put("address", address("Linz", "4020", "AT"));
        body.put("authorization", Map.of("authorization", true, "privacy", true, "withdrawal", true, "terms", true));
        return body;
    }

    private static Map<String, Object> companyCustomer() {
        Map<String, Object> body = privateCustomer("Huber");
        body.put("customerType", "FIRMA");
        body.put("companyName", "Muster GmbH");
        return body;
    }

    private ValidatableResponse post(Map<String, Object> body) throws Exception {
        return given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo")).contentType("application/json")
                .body(JSON.writeValueAsString(body)).when().post("/api/partner/customers").then();
    }

    private ValidatableResponse put(long id, Map<String, Object> body) throws Exception {
        return given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo")).contentType("application/json")
                .body(JSON.writeValueAsString(body)).when().put("/api/partner/customers/" + id).then();
    }

    private static void rejected(ValidatableResponse response, String message) {
        response.statusCode(400).body("message", is(message));
    }

    @Test
    void completePrivateCustomerIsCreated() throws Exception {
        post(privateCustomer("Privat-Komplett")).statusCode(200)
                .body("customerType", is("PRIVAT"))
                .body("companyName", nullValue())
                .body("salutation", is("FRAU"))
                .body("language", is("DE"))
                .body("address.country", is("AT"))
                .body("deliveryAddress", nullValue())
                .body("displayName", is("Anna Privat-Komplett"))
                .body("createdAt", notNullValue());
    }

    @Test
    void companyCustomerWithDeliveryAddressIsCreated() throws Exception {
        Map<String, Object> body = companyCustomer();
        body.put("deliveryAddress", address("Wels", "4600", "DE"));
        post(body).statusCode(200)
                .body("customerType", is("FIRMA"))
                .body("companyName", is("Muster GmbH"))
                .body("displayName", is("Muster GmbH"))
                .body("deliveryAddress.city", is("Wels"))
                .body("deliveryAddress.country", is("DE"));
    }

    @Test
    void eachMissingFieldIsRejectedWithItsMessage() throws Exception {
        Map<String, String> messages = Map.of(
                "customerType", "Kundentyp ist erforderlich.",
                "salutation", "Anrede ist erforderlich.",
                "firstName", "Vorname ist erforderlich.",
                "phone", "Telefonnummer ist erforderlich.",
                "language", "Sprache ist erforderlich.");
        long before = Kunde.count();
        for (Map.Entry<String, String> entry : messages.entrySet()) {
            Map<String, Object> body = privateCustomer("Fehlt");
            body.remove(entry.getKey());
            rejected(post(body), entry.getValue());
        }
        Map<String, Object> company = companyCustomer();
        company.put("companyName", " ");
        rejected(post(company), "Firmenname ist erforderlich.");
        for (String field : List.of("lastName", "email", "address")) {
            Map<String, Object> body = privateCustomer("Fehlt");
            body.remove(field);
            post(body).statusCode(400);
        }
        assertEquals(before, Kunde.count());
    }

    @Test
    void invalidTelephoneSalutationAndCountryAreRejected() throws Exception {
        for (String phone : List.of("abc", "12-34", "0".repeat(31))) {
            Map<String, Object> body = privateCustomer("Telefon");
            body.put("phone", phone);
            rejected(post(body), "Telefonnummer ist ungültig.");
        }
        Map<String, Object> salutation = privateCustomer("Anrede");
        salutation.put("salutation", "Herrin");
        rejected(post(salutation), "Bitte eine gültige Anrede wählen.");
        for (String country : List.of("CH", "Österreich")) {
            Map<String, Object> body = privateCustomer("Land");
            body.put("address", address("Linz", "4020", country));
            rejected(post(body), "Bitte Österreich oder Deutschland wählen.");
        }
        Map<String, Object> delivery = privateCustomer("Lieferung");
        delivery.put("deliveryAddress", address("Wels", " ", "AT"));
        rejected(post(delivery), "Lieferadresse: Postleitzahl ist erforderlich.");
    }

    @Test
    void privateTypeClearsCompanyNameAndDeliveryAddressCanBeRemoved() throws Exception {
        Map<String, Object> body = companyCustomer();
        body.put("deliveryAddress", address("Wels", "4600", "AT"));
        long id = post(body).statusCode(200).extract().jsonPath().getLong("id");

        body.put("customerType", "PRIVAT");
        body.put("deliveryAddress", null);
        put(id, body).statusCode(200)
                .body("companyName", nullValue())
                .body("displayName", is("Anna Huber"))
                .body("deliveryAddress", nullValue());
        QuarkusTransaction.requiringNew().run(() -> {
            Kunde kunde = Kunde.findById(id);
            assertEquals(null, kunde.companyName);
            assertEquals(null, kunde.deliveryAddress);
        });

        Map<String, Object> privateWithCompany = privateCustomer("Ohne Firma");
        privateWithCompany.put("companyName", "Soll weg GmbH");
        post(privateWithCompany).statusCode(200).body("companyName", nullValue());
    }

    @Test
    void legacyCustomerShowsHintAndEditRequiresMissingValues() throws Exception {
        long id = QuarkusTransaction.requiringNew().call(() -> {
            Kunde legacy = new Kunde();
            legacy.ownerPartner = Partner.find("partnerNumber", "PARTNER-DEMO").firstResult();
            legacy.lastName = "Altbestand";
            legacy.firstName = "Otto";
            legacy.email = "otto@example.at";
            legacy.address = new Address("Altweg 1", "4020", "Linz", "Ö");
            legacy.doiStatus = DoiStatus.BESTAETIGT;
            legacy.doiLegacy = true;
            legacy.persist();
            return legacy.id;
        });
        given().auth().oauth2(tokens.tokenFor("partner-demo", "partner-demo"))
                .when().get("/api/partner/customers").then().statusCode(200)
                .body("find { it.id == " + id + " }.missingFields", contains("Anrede", "Telefon", "Sprache", "Land"))
                .body("find { it.id == " + id + " }.createdAt", nullValue())
                .body("find { it.id == " + id + " }.dataIncomplete", is(false));

        Map<String, Object> incomplete = privateCustomer("Altbestand");
        incomplete.put("email", "otto@example.at");
        incomplete.remove("salutation");
        rejected(put(id, incomplete), "Anrede ist erforderlich.");
        QuarkusTransaction.requiringNew().run(() -> assertEquals("Ö", Kunde.<Kunde>findById(id).address.country));

        incomplete.put("salutation", "HERR");
        put(id, incomplete).statusCode(200)
                .body("missingFields", empty())
                .body("doiStatus", is("BESTAETIGT"));
    }
}
