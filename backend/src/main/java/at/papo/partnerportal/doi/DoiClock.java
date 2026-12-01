package at.papo.partnerportal.doi;

import jakarta.enterprise.context.ApplicationScoped;

import java.time.Instant;

// Time source of the DOI deadlines, replaceable in tests (QuarkusMock) to move past a deadline.
@ApplicationScoped
public class DoiClock {

    public Instant now() {
        return Instant.now();
    }
}
