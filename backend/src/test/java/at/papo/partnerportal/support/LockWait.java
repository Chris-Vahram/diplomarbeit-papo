package at.papo.partnerportal.support;

import at.papo.partnerportal.partner.Partner;
import io.quarkus.narayana.jta.QuarkusTransaction;

// For race tests: returns once another session really waits for a row lock, so the test does not
// depend on timing. The caller holds the lock in its own transaction.
public final class LockWait {

    private LockWait() {
    }

    public static void await() throws InterruptedException {
        for (int attempt = 0; attempt < 200; attempt++) {
            long waiting = QuarkusTransaction.requiringNew().call(() -> ((Number) Partner.getEntityManager().createNativeQuery(
                    "select count(*) from pg_stat_activity where datname = current_database() and wait_event_type = 'Lock'")
                    .getSingleResult()).longValue());
            if (waiting > 0) {
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("No session waits for a lock");
    }
}
