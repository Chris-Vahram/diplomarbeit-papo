package at.papo.partnerportal.legal;

import java.time.Instant;

// One legal text version for the public page /rechtstexte/<kind>/<version>. For PLATZHALTER the
// text and date are null and placeholder is true.
public record PublicLegalTextDto(
        String kind,
        String title,
        String version,
        String text,
        Instant firstSeenAt,
        boolean placeholder
) {
}
