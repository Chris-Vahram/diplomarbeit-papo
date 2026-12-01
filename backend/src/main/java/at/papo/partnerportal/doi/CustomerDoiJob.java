package at.papo.partnerportal.doi;

import io.quarkus.logging.Log;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

// Hourly DOI deadlines (design D7): a delay of up to one hour is irrelevant for deadlines given in
// calendar days. Each customer runs in its own transaction; a failure is logged and the run goes on.
@ApplicationScoped
public class CustomerDoiJob {

    @Inject
    CustomerDoiService doiService;

    @Scheduled(every = "1h", delayed = "60s", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    public void run() {
        for (Long id : doiService.dueForExpiry()) {
            step("Ablauf", id, () -> doiService.expire(id));
        }
        for (Long id : doiService.dueForDeletion()) {
            step("Löschung", id, () -> doiService.delete(id));
        }
    }

    private void step(String name, Long id, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            Log.errorf("DOI-%s für Endkunde %d fehlgeschlagen: %s", name, id, e.getClass().getSimpleName());
        }
    }
}
