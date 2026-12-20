package at.papo.partnerportal.shop;

import java.time.Instant;
import java.util.List;

// "Shop-Einstellungen" (shop-settings spec). revision: send back on save (409 when outdated).
public record ShopSettingsDto(boolean reminderEnabled, int reminderAfterDays, Integer reminderRepeatDays,
                              List<String> recipients, long revision, Instant updatedAt, String updatedBy) {

    static ShopSettingsDto from(ShopSettings settings) {
        return new ShopSettingsDto(settings.reminderEnabled, settings.reminderAfterDays, settings.reminderRepeatDays,
                settings.recipients(), settings.revision, settings.updatedAt, settings.updatedBy);
    }

    public record Update(Boolean reminderEnabled, Integer reminderAfterDays, Integer reminderRepeatDays,
                         List<String> recipients, Long revision) {
    }
}
