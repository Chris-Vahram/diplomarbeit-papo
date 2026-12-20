package at.papo.partnerportal.shop;

import at.papo.partnerportal.common.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

import static at.papo.partnerportal.shop.ShopPermissionPolicy.Mode;

// The company's permission matrix (endkundenshop-basic-mode Decision 1): one mode and, where the
// point has one, a default per ShopPermissionPoint, stored as {"<POINT>": {"mode", "default"}} in
// ShopSettings.permissions. Missing entries resolve to "Partner mit Freigabe", so companies
// without settings keep reviewing every change as before. The preset is never stored but derived from the modes.
public final class ShopPermissions {

    public enum Preset { BASIC, ADVANCED, CUSTOM }

    public static final int MAX_FREE_PAGES = 3;
    static final List<ShopPageSlot> TEMPLATE_SLOTS = List.of(ShopPageSlot.HOME, ShopPageSlot.ARTICLES,
            ShopPageSlot.ARTICLE_DETAIL);
    // Basic-Light: these three need review, everything else is set by the company.
    private static final List<ShopPermissionPoint> BASIC_EDITABLE = List.of(ShopPermissionPoint.TEXTS,
            ShopPermissionPoint.ARTICLES, ShopPermissionPoint.CONTACT);

    private final Map<ShopPermissionPoint, Mode> modes = new EnumMap<>(ShopPermissionPoint.class);
    String form;
    ObjectNode colors;
    String headingFont;
    String bodyFont;
    final Map<ShopPageSlot, String> templates = new EnumMap<>(ShopPageSlot.class);
    int freePagesMax = MAX_FREE_PAGES;
    boolean inquiryForm;

    // baseTheme: the shop default theme (theme.json), source of the design defaults. Every point
    // starts as "Partner mit Freigabe": a company without settings keeps the review of every
    // change it had before the matrix (shop-permissions "Companies without settings").
    private ShopPermissions(JsonNode baseTheme) {
        Arrays.stream(ShopPermissionPoint.values()).forEach(point -> modes.put(point, Mode.REVIEW));
        form = baseTheme.path("form").asText("klar");
        colors = baseTheme.get("colors").deepCopy();
        headingFont = baseTheme.path("headingFont").asText();
        bodyFont = baseTheme.path("bodyFont").asText();
        TEMPLATE_SLOTS.forEach(slot -> templates.put(slot, slot.defaultTemplate));
    }

    // Settings of a company that never saved any.
    static ShopPermissions unset(JsonNode baseTheme) {
        return new ShopPermissions(baseTheme);
    }

    public static ShopPermissions advanced(JsonNode baseTheme) {
        return new ShopPermissions(baseTheme).withPreset(Preset.ADVANCED);
    }

    // Stored value; unknown or invalid entries fall back to the unset state, never fail a read.
    static ShopPermissions stored(String json, JsonNode baseTheme, JsonNodeReader reader) {
        ShopPermissions permissions = new ShopPermissions(baseTheme);
        if (json == null || json.isBlank()) {
            return permissions;
        }
        try {
            permissions.apply(reader.read(json), (slot, id) -> true, false);
        } catch (RuntimeException invalid) {
            return new ShopPermissions(baseTheme);
        }
        return permissions;
    }

    // A company's save: every entry is checked; templateExists(slot, id) checks the catalogue.
    static ShopPermissions parse(JsonNode request, JsonNode baseTheme, BiPredicate<ShopPageSlot, String> templateExists) {
        if (request == null || !request.isObject()) {
            throw new ApiException(400, "Die Anpassungen durch Partner sind ungültig. Bitte die Seite neu laden.");
        }
        ShopPermissions permissions = new ShopPermissions(baseTheme);
        permissions.apply(request, templateExists, true);
        return permissions;
    }

    public interface JsonNodeReader {
        JsonNode read(String json);
    }

    private void apply(JsonNode json, BiPredicate<ShopPageSlot, String> templateExists, boolean strict) {
        for (Iterator<Map.Entry<String, JsonNode>> it = json.fields(); it.hasNext(); ) {
            Map.Entry<String, JsonNode> entry = it.next();
            ShopPermissionPoint point = Arrays.stream(ShopPermissionPoint.values())
                    .filter(candidate -> candidate.name().equals(entry.getKey())).findFirst().orElse(null);
            if (point == null) {
                if (strict) {
                    throw new ApiException(400, "Unbekannter Punkt „" + entry.getKey() + "“.");
                }
                continue;
            }
            JsonNode mode = entry.getValue().get("mode");
            Mode parsed = mode == null || !mode.isTextual() ? null : Arrays.stream(Mode.values())
                    .filter(candidate -> candidate.name().equals(mode.asText())).findFirst().orElse(null);
            if (parsed == null) {
                throw new ApiException(400, "Für „" + point.label + "“ fehlt die Angabe, wer ändern darf.");
            }
            modes.put(point, parsed);
            JsonNode value = entry.getValue().get("default");
            if (value != null && !value.isNull()) {
                applyDefault(point, value, templateExists);
            }
        }
    }

    private void applyDefault(ShopPermissionPoint point, JsonNode value, BiPredicate<ShopPageSlot, String> templateExists) {
        switch (point.valueType) {
            case FORM -> {
                if (!value.isTextual() || !ShopThemeValidator.FORMS.contains(value.asText())) {
                    throw new ApiException(400, "Der Gestaltungsstil ist unbekannt.");
                }
                form = value.asText();
            }
            case COLORS -> {
                ShopColors.validate(value, true, " in den Vorgaben");
                colors = (ObjectNode) value.deepCopy();
            }
            case FONTS -> {
                headingFont = font(value.get("headingFont"));
                bodyFont = font(value.get("bodyFont"));
            }
            case TEMPLATES -> {
                for (ShopPageSlot slot : TEMPLATE_SLOTS) {
                    JsonNode id = value.get(slot.name());
                    if (id == null) {
                        continue;
                    }
                    if (!id.isTextual() || !templateExists.test(slot, id.asText())) {
                        throw new ApiException(400, "Die Vorlage für die Seite „" + slot.menuName + "“ gibt es nicht.");
                    }
                    templates.put(slot, id.asText());
                }
            }
            case MAX_PAGES -> {
                if (!value.canConvertToInt() || value.asInt() < 0 || value.asInt() > MAX_FREE_PAGES) {
                    throw new ApiException(400, "Bitte höchstens " + MAX_FREE_PAGES + " eigene Seiten erlauben.");
                }
                freePagesMax = value.asInt();
            }
            case ON_OFF -> {
                if (!value.isBoolean()) {
                    throw new ApiException(400, "Bitte angeben, ob das Anfrageformular angezeigt wird.");
                }
                inquiryForm = value.asBoolean();
            }
            case NONE -> {
                // Fixed rule, nothing to store.
            }
        }
    }

    private static String font(JsonNode value) {
        if (value == null || !value.isTextual() || ShopFont.byId(value.asText()).isEmpty()) {
            throw new ApiException(400, "Die Schrift ist nicht in der Schriftenliste.");
        }
        return value.asText();
    }

    public Mode mode(ShopPermissionPoint point) {
        return modes.get(point);
    }

    public boolean locked(ShopPermissionPoint point) {
        return modes.get(point) == Mode.COMPANY;
    }

    public boolean editable(ShopPermissionPoint point) {
        return !locked(point);
    }

    void setMode(ShopPermissionPoint point, Mode mode) {
        modes.put(point, mode);
    }

    // Presets set modes and the maximum of free pages only; other defaults stay.
    ShopPermissions withPreset(Preset preset) {
        for (ShopPermissionPoint point : ShopPermissionPoint.values()) {
            modes.put(point, presetMode(preset, point));
        }
        freePagesMax = preset == Preset.BASIC ? 0 : MAX_FREE_PAGES;
        return this;
    }

    private static Mode presetMode(Preset preset, ShopPermissionPoint point) {
        if (preset == Preset.ADVANCED) {
            return Mode.FREE;
        }
        return BASIC_EDITABLE.contains(point) ? Mode.REVIEW : Mode.COMPANY;
    }

    public Preset preset() {
        for (Preset preset : List.of(Preset.BASIC, Preset.ADVANCED)) {
            if (Arrays.stream(ShopPermissionPoint.values()).allMatch(point -> modes.get(point) == presetMode(preset, point))) {
                return preset;
            }
        }
        return Preset.CUSTOM;
    }

    public boolean anyEditable() {
        return modes.values().stream().anyMatch(mode -> mode != Mode.COMPANY);
    }

    public boolean anyLocked() {
        return modes.values().stream().anyMatch(mode -> mode == Mode.COMPANY);
    }

    // The company defaults as a theme.
    ObjectNode defaultTheme() {
        ObjectNode theme = JsonNodeFactory.instance.objectNode();
        theme.set("colors", colors.deepCopy());
        theme.put("headingFont", headingFont);
        theme.put("bodyFont", bodyFont);
        theme.put("form", form);
        return theme;
    }

    String template(ShopPageSlot slot) {
        return templates.get(slot);
    }

    // Storage and API form: every point with its mode and, where it has one, its default.
    public ObjectNode toJson() {
        ObjectNode json = JsonNodeFactory.instance.objectNode();
        for (ShopPermissionPoint point : ShopPermissionPoint.values()) {
            ObjectNode entry = json.putObject(point.name());
            entry.put("mode", modes.get(point).name());
            switch (point.valueType) {
                case FORM -> entry.put("default", form);
                case COLORS -> entry.set("default", colors.deepCopy());
                case FONTS -> {
                    ObjectNode fonts = entry.putObject("default");
                    fonts.put("headingFont", headingFont);
                    fonts.put("bodyFont", bodyFont);
                }
                case TEMPLATES -> {
                    ObjectNode chosen = entry.putObject("default");
                    templates.forEach((slot, id) -> chosen.put(slot.name(), id));
                }
                case MAX_PAGES -> entry.put("default", freePagesMax);
                case ON_OFF -> entry.put("default", inquiryForm);
                case NONE -> {
                    // No default to store.
                }
            }
        }
        return json;
    }
}
