package at.papo.partnerportal.shop;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.List;
import java.util.Map;

// "Shop-Einstellungen" (shop-settings spec). revision: send back on save (409 when outdated).
// permissions: the matrix "Anpassungen durch Partner" ({"<POINT>": {"mode", "default"}}, shop-permissions
// spec); preset: derived from the modes (BASIC, ADVANCED, CUSTOM); affectedShops: enabled shops of
// the company, named in the confirmation; options: points, templates and fonts for the page.
public record ShopSettingsDto(boolean reminderEnabled, int reminderAfterDays, Integer reminderRepeatDays,
                              List<String> recipients, JsonNode permissions, String preset, long affectedShops,
                              Options options, long revision, Instant updatedAt, String updatedBy) {

    public record Options(List<Point> points, Map<String, List<Choice>> templates, List<Choice> fonts,
                          List<Choice> forms) {
    }

    public record Point(String id, String label, String description, String valueType) {
    }

    public record Choice(String id, String name) {
    }

    // permissions: null = keep the stored matrix.
    public record Update(Boolean reminderEnabled, Integer reminderAfterDays, Integer reminderRepeatDays,
                         List<String> recipients, JsonNode permissions, Long revision) {
    }
}
