package at.papo.partnerportal.doi;

import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.mail.CustomerEmail;
import io.quarkus.narayana.jta.QuarkusTransaction;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static io.restassured.RestAssured.given;

// Shared steps of the DOI tests (add-customer-double-opt-in).
public final class DoiTestSupport {

    public static final String ADDRESS = "{\"street\":\"Hauptstraße\",\"postalCode\":\"4020\","
            + "\"city\":\"Linz\",\"country\":\"AT\"}";
    public static final String ALL_CHECKED = "{\"authorization\":true,\"privacy\":true,\"withdrawal\":true,\"terms\":true}";

    private DoiTestSupport() {
    }

    public static String body(String lastName, String email, String authorization) {
        return "{\"lastName\":\"" + lastName + "\",\"firstName\":\"Jürgen\",\"phone\":\"0732 123456\","
                + "\"customerType\":\"PRIVAT\",\"salutation\":\"HERR\",\"language\":\"DE\","
                + (email != null ? "\"email\":\"" + email + "\"," : "")
                + (authorization != null ? "\"authorization\":" + authorization + "," : "")
                + "\"address\":" + ADDRESS + "}";
    }

    public static io.restassured.response.Response create(String token, String lastName, String email) {
        return given().auth().oauth2(token).contentType("application/json")
                .body(body(lastName, email, ALL_CHECKED))
                .when().post("/api/partner/customers");
    }

    public static long createId(String token, String lastName, String email) {
        return create(token, lastName, email).then().statusCode(200).extract().jsonPath().getLong("id");
    }

    // A valid link for the customer, as the DOI mail would carry it (newer links invalidate older).
    public static String issueToken(long kundeId, CustomerDoiToken.Kind kind, Instant expiresAt) {
        return QuarkusTransaction.requiringNew().call(() -> {
            Kunde kunde = Kunde.findById(kundeId);
            CustomerDoiToken.update("usedAt = ?1 where kunde = ?2 and usedAt is null", Instant.now(), kunde);
            String token = DoiTokens.generate();
            CustomerDoiToken doiToken = new CustomerDoiToken();
            doiToken.kunde = kunde;
            doiToken.tokenHash = DoiTokens.hash(token);
            doiToken.kind = kind;
            doiToken.expiresAt = expiresAt;
            doiToken.createdAt = Instant.now();
            doiToken.persist();
            return token;
        });
    }

    // The plain token of the newest unsent DOI mail of the customer.
    public static String pendingLink(long kundeId) {
        return QuarkusTransaction.requiringNew().call(() -> CustomerEmail.<CustomerEmail>find(
                        "kunde.id = ?1 and linkToken is not null order by id desc", kundeId).firstResult().linkToken);
    }

    public static List<CustomerEmail> mails(long kundeId) {
        return QuarkusTransaction.requiringNew().call(() ->
                CustomerEmail.<CustomerEmail>find("kunde.id = ?1 order by id", kundeId).list());
    }

    public static Kunde kunde(long id) {
        return QuarkusTransaction.requiringNew().call(() -> Kunde.findById(id));
    }

    public static List<String> captureLogs(Runnable action) {
        List<String> messages = new ArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                messages.add(String.valueOf(new java.util.logging.SimpleFormatter().formatMessage(record)));
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        Logger root = Logger.getLogger("");
        root.addHandler(handler);
        try {
            action.run();
        } finally {
            root.removeHandler(handler);
        }
        return messages;
    }
}
