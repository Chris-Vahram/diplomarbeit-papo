package at.papo.partnerportal.support;

import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.customer.DoiStatus;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.partner.Partner;
import io.quarkus.narayana.jta.QuarkusTransaction;

import java.time.Instant;

// Orders need a saved, DOI-confirmed customer (add-customer-double-opt-in D9/D10); tests that
// used to send inline customer data create one here.
public final class TestCustomers {

    private TestCustomers() {
    }

    public static long confirmed(String partnerNumber, String lastName) {
        return confirmed(partnerNumber, lastName, null);
    }

    public static long confirmed(String partnerNumber, String lastName, String email) {
        return QuarkusTransaction.requiringNew().call(() ->
                persist(Partner.<Partner>find("partnerNumber", partnerNumber).firstResult(), lastName, email));
    }

    public static long confirmedFor(long partnerId, String lastName) {
        return QuarkusTransaction.requiringNew().call(() -> persist(Partner.findById(partnerId), lastName, null));
    }

    public static long withStatus(String partnerNumber, String lastName, String email, DoiStatus status) {
        return QuarkusTransaction.requiringNew().call(() -> {
            Kunde kunde = Kunde.findById(persist(Partner.<Partner>find("partnerNumber", partnerNumber).firstResult(),
                    lastName, email));
            kunde.doiStatus = status;
            return kunde.id;
        });
    }

    private static long persist(Partner partner, String lastName, String email) {
        Kunde kunde = new Kunde();
        kunde.ownerPartner = partner;
        kunde.lastName = lastName;
        kunde.firstName = "Jürgen";
        kunde.email = email;
        kunde.address = new Address("Teststr.", "1", "4020", "Linz", "Österreich");
        kunde.doiStatus = DoiStatus.BESTAETIGT;
        kunde.doiConfirmedAt = Instant.now();
        kunde.persist();
        return kunde.id;
    }
}
