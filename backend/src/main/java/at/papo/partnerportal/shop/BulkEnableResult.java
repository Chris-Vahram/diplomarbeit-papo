package at.papo.partnerportal.shop;

import java.util.List;

// Result of the bulk enablement (add-shop-enablement Decision 4): enabled partners with their
// assigned identifier, skipped partners with a German reason.
public record BulkEnableResult(List<Enabled> enabled, List<Skipped> skipped) {

    public record Enabled(Long partnerId, String name, String kennung) {
    }

    public record Skipped(Long partnerId, String name, String reason) {
    }
}
