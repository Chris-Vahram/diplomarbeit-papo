package at.papo.partnerportal.shop;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class ShopEnableRequests {

    private ShopEnableRequests() {
    }

    // Single enablement: the identifier the company confirmed; null or blank keeps or suggests one.
    public record Enable(String kennung) {
    }

    public record BulkEnable(@NotEmpty(message = "Bitte mindestens einen Partner auswählen.")
                             @Size(max = 1000, message = "Bitte höchstens 1000 Partner auf einmal auswählen.")
                             List<Long> partnerIds) {
    }
}
