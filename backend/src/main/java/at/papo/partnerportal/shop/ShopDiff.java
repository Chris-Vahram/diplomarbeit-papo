package at.papo.partnerportal.shop;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.MissingNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.TextNode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

// Difference between two whole shop states (add-shop-change-review Decision 2): the live
// snapshot as base, the draft or a submission as target. One list serves the review requirement,
// the partner's change list before submitting, the company's review view (jump to and mark the
// section by blockId) and the text kept with a rejection. Pages are matched by id, then by slot,
// then by address; blocks by their UUID, so a moved block is not reported as removed + added.
public final class ShopDiff {

    public enum Area { PAGE, PAGE_META, BLOCK, THEME }

    public enum Kind { ADDED, REMOVED, CHANGED, MOVED }

    // pageId/segment: the page in the target state (for a removed page: in the base state);
    // baseSegment: its address in the base state (null for an added page), so "Vorher" can show
    // removed sections. field: the changed page, block or design field, null for whole items.
    public record Entry(Area area, Kind kind, Long pageId, String pageName, String segment, String baseSegment,
                        String blockId, String blockType, String field, String label) {
    }

    // German field labels in display order; a block type may override one (hero image, form intro).
    private static final Map<String, String> FIELD_LABELS = new LinkedHashMap<>();
    private static final Map<String, String> TYPE_FIELD_LABELS = Map.of(
            "hero.imageId", "Hintergrundbild",
            "inquiry-form.text", "Einleitung");
    private static final Set<String> IMAGE_FIELDS = Set.of("logoId", "imageId");
    private static final Map<String, String> THEME_LABELS = new LinkedHashMap<>();
    private static final Map<String, String> COLOR_LABELS = new LinkedHashMap<>();

    static {
        FIELD_LABELS.put("logoId", "Logo");
        FIELD_LABELS.put("title", "Titel");
        FIELD_LABELS.put("heading", "Überschrift");
        FIELD_LABELS.put("name", "Name");
        FIELD_LABELS.put("role", "Funktion");
        FIELD_LABELS.put("text", "Text");
        FIELD_LABELS.put("imageId", "Bild");
        FIELD_LABELS.put("alt", "Bildbeschreibung");
        FIELD_LABELS.put("caption", "Bildunterschrift");
        FIELD_LABELS.put("buttonLabel", "Beschriftung der Schaltfläche");
        FIELD_LABELS.put("buttonPage", "Ziel der Schaltfläche");
        FIELD_LABELS.put("categoryId", "Kategorie");
        FIELD_LABELS.put("articleIds", "Artikelauswahl");
        FIELD_LABELS.put("email", "E-Mail");
        FIELD_LABELS.put("phone", "Telefon");
        FIELD_LABELS.put("align", "Ausrichtung");
        FIELD_LABELS.put("width", "Breite");
        FIELD_LABELS.put("imagePosition", "Bildposition");
        FIELD_LABELS.put("columns", "Spalten");
        FIELD_LABELS.put("size", "Größe");
        FIELD_LABELS.put("divider", "Trennlinie");
        FIELD_LABELS.put("spacing", "Abstand");
        FIELD_LABELS.put("background", "Hintergrund");
        FIELD_LABELS.put("colors", "Farben");

        COLOR_LABELS.put("primary", "Hauptfarbe");
        COLOR_LABELS.put("accent", "Akzentfarbe");
        COLOR_LABELS.put("background", "Seitenhintergrund");
        COLOR_LABELS.put("surface", "Flächen");
        COLOR_LABELS.put("text", "Textfarbe");

        THEME_LABELS.put("headingFont", "Schrift der Überschriften");
        THEME_LABELS.put("bodyFont", "Schrift des Fließtexts");
        THEME_LABELS.put("form", "Form");
    }

    private ShopDiff() {
    }

    // Order: pages of the target in navigation order (each with its own entries), then removed
    // pages, then the design.
    public static List<Entry> compute(ShopState base, ShopState target) {
        List<JsonNode> basePages = base == null ? List.of() : base.pages();
        List<JsonNode> targetPages = target.pages();
        Map<JsonNode, JsonNode> matched = matchPages(basePages, targetPages);
        Set<JsonNode> matchedBase = Collections.newSetFromMap(new IdentityHashMap<>());
        matchedBase.addAll(matched.values());

        // Matched pages are compared by their index in the base state.
        List<String> targetOrder = targetPages.stream().filter(matched::containsKey)
                .map(page -> String.valueOf(indexOf(basePages, matched.get(page)))).toList();
        List<String> baseOrder = new ArrayList<>();
        for (int index = 0; index < basePages.size(); index++) {
            if (matchedBase.contains(basePages.get(index))) {
                baseOrder.add(String.valueOf(index));
            }
        }
        Set<String> movedPages = moved(targetOrder, baseOrder);

        List<Entry> entries = new ArrayList<>();
        for (JsonNode page : targetPages) {
            JsonNode before = matched.get(page);
            if (before == null) {
                entries.add(new Entry(Area.PAGE, Kind.ADDED, pageId(page), name(page), segment(page), null, null, null,
                        null, "Neue Seite „" + name(page) + "“"));
                continue;
            }
            if (movedPages.contains(String.valueOf(indexOf(basePages, before)))) {
                entries.add(new Entry(Area.PAGE_META, Kind.MOVED, pageId(page), name(page), segment(page),
                        segment(before), null, null, "position", "Seite „" + name(page) + "“ verschoben"));
            }
            pageMeta(entries, before, page);
            blocks(entries, before, page);
        }
        for (JsonNode page : basePages) {
            if (!matchedBase.contains(page)) {
                entries.add(new Entry(Area.PAGE, Kind.REMOVED, pageId(page), name(page), segment(page), segment(page),
                        null, null, null, "Seite „" + name(page) + "“ gelöscht"));
            }
        }
        theme(entries, base == null ? MissingNode.getInstance() : base.theme(), target.theme());
        return entries;
    }

    // Target page -> base page (by identity: two pages may have equal content).
    private static Map<JsonNode, JsonNode> matchPages(List<JsonNode> basePages, List<JsonNode> targetPages) {
        Map<JsonNode, JsonNode> matched = new IdentityHashMap<>();
        List<JsonNode> open = new ArrayList<>(basePages);
        List<Function<JsonNode, Object>> keys = List.of(page -> page.path("pageId").asLong(),
                page -> page.hasNonNull("slot") ? page.get("slot").asText() : null, ShopDiff::segment);
        for (Function<JsonNode, Object> key : keys) {
            for (JsonNode page : targetPages) {
                Object value = key.apply(page);
                if (matched.containsKey(page) || value == null) {
                    continue;
                }
                for (JsonNode candidate : open) {
                    if (value.equals(key.apply(candidate))) {
                        matched.put(page, candidate);
                        open.remove(candidate);
                        break;
                    }
                }
            }
        }
        return matched;
    }

    private static int indexOf(List<JsonNode> pages, JsonNode page) {
        for (int index = 0; index < pages.size(); index++) {
            if (pages.get(index) == page) {
                return index;
            }
        }
        return -1;
    }

    private static void pageMeta(List<Entry> entries, JsonNode before, JsonNode page) {
        String name = name(page);
        if (!Objects.equals(before.path("menuName").asText(), page.path("menuName").asText())) {
            entries.add(meta(page, before, "menuName", name + ": Menüname geändert"));
        }
        if (!Objects.equals(segment(before), segment(page))) {
            entries.add(meta(page, before, "segment", name + ": Seitenadresse geändert"));
        }
        if (before.path("online").asBoolean() != page.path("online").asBoolean()) {
            entries.add(meta(page, before, "online",
                    name + (page.path("online").asBoolean() ? ": online geschaltet" : ": offline geschaltet")));
        }
        if (!Objects.equals(text(before.get("seoTitle")), text(page.get("seoTitle")))) {
            entries.add(meta(page, before, "seoTitle", name + ": Titel für Suchmaschinen geändert"));
        }
        if (!Objects.equals(text(before.get("seoDescription")), text(page.get("seoDescription")))) {
            entries.add(meta(page, before, "seoDescription", name + ": Beschreibung für Suchmaschinen geändert"));
        }
    }

    private static Entry meta(JsonNode page, JsonNode before, String field, String label) {
        return new Entry(Area.PAGE_META, Kind.CHANGED, pageId(page), name(page), segment(page), segment(before),
                null, null, field, label);
    }

    private static void blocks(List<Entry> entries, JsonNode before, JsonNode page) {
        String name = name(page);
        Map<String, JsonNode> baseBlocks = blocksById(before);
        Map<String, JsonNode> targetBlocks = blocksById(page);
        List<String> targetCommon = targetBlocks.keySet().stream().filter(baseBlocks::containsKey).toList();
        List<String> baseCommon = baseBlocks.keySet().stream().filter(targetBlocks::containsKey).toList();
        Set<String> moved = moved(targetCommon, baseCommon);
        for (Map.Entry<String, JsonNode> item : targetBlocks.entrySet()) {
            String id = item.getKey();
            JsonNode block = item.getValue();
            JsonNode old = baseBlocks.get(id);
            String type = block.path("type").asText();
            if (old == null) {
                entries.add(block(Kind.ADDED, page, before, id, type, null,
                        name + ": Abschnitt „" + typeLabel(type) + "“ hinzugefügt"));
                continue;
            }
            if (moved.contains(id)) {
                entries.add(block(Kind.MOVED, page, before, id, type, null,
                        name + ": Abschnitt „" + typeLabel(type) + "“ verschoben"));
            }
            if (!type.equals(old.path("type").asText())) {
                entries.add(block(Kind.CHANGED, page, before, id, type, null,
                        name + ": Abschnitt „" + typeLabel(type) + "“ geändert"));
                continue;
            }
            for (String field : fieldOrder(old.path("config"), block.path("config"))) {
                JsonNode was = value(old.path("config"), field);
                JsonNode now = value(block.path("config"), field);
                if (!was.equals(now)) {
                    entries.add(block(Kind.CHANGED, page, before, id, type, field,
                            name + ": " + fieldLabel(type, field) + " " + changeWord(field, was, now)));
                }
            }
        }
        baseBlocks.forEach((id, block) -> {
            if (!targetBlocks.containsKey(id)) {
                String type = block.path("type").asText();
                entries.add(block(Kind.REMOVED, page, before, id, type, null,
                        name + ": Abschnitt „" + typeLabel(type) + "“ entfernt"));
            }
        });
    }

    private static Entry block(Kind kind, JsonNode page, JsonNode before, String blockId, String type, String field,
                               String label) {
        return new Entry(Area.BLOCK, kind, pageId(page), name(page), segment(page), segment(before), blockId, type,
                field, label);
    }

    private static void theme(List<Entry> entries, JsonNode before, JsonNode after) {
        JsonNode oldColors = before.path("colors");
        JsonNode newColors = after.path("colors");
        for (String role : union(COLOR_LABELS.keySet(), oldColors, newColors)) {
            if (!value(oldColors, role).equals(value(newColors, role))) {
                entries.add(themeEntry("colors." + role, COLOR_LABELS.getOrDefault(role, role)));
            }
        }
        for (String field : THEME_LABELS.keySet()) {
            JsonNode was = field.equals("form") ? form(before) : value(before, field);
            JsonNode now = field.equals("form") ? form(after) : value(after, field);
            if (!was.equals(now)) {
                entries.add(themeEntry(field, THEME_LABELS.get(field)));
            }
        }
    }

    private static Entry themeEntry(String field, String fieldLabel) {
        return new Entry(Area.THEME, Kind.CHANGED, null, null, null, null, null, null, field,
                "Design: " + fieldLabel + " geändert");
    }

    // Older themes have no "form"; the renderer treats it as "klar".
    private static JsonNode form(JsonNode theme) {
        JsonNode form = value(theme, "form");
        return form.isNull() ? TextNode.valueOf("klar") : form;
    }

    private static String changeWord(String field, JsonNode was, JsonNode now) {
        if (!IMAGE_FIELDS.contains(field)) {
            return "geändert";
        }
        if (was.isNull()) {
            return "hinzugefügt";
        }
        return now.isNull() ? "entfernt" : "ersetzt";
    }

    private static List<String> fieldOrder(JsonNode oldConfig, JsonNode newConfig) {
        return new ArrayList<>(union(FIELD_LABELS.keySet(), oldConfig, newConfig));
    }

    // Known names in display order, then unknown names in the order they appear.
    private static Set<String> union(Set<String> known, JsonNode first, JsonNode second) {
        Set<String> present = new HashSet<>();
        first.fieldNames().forEachRemaining(present::add);
        second.fieldNames().forEachRemaining(present::add);
        Set<String> ordered = new LinkedHashSet<>();
        known.stream().filter(present::contains).forEach(ordered::add);
        first.fieldNames().forEachRemaining(ordered::add);
        second.fieldNames().forEachRemaining(ordered::add);
        return ordered;
    }

    // Missing, null and empty text count as the same "no value".
    private static JsonNode value(JsonNode object, String field) {
        JsonNode value = object.path(field);
        if (value.isMissingNode() || value.isNull() || (value.isTextual() && value.asText().isEmpty())
                || (value.isArray() && value.isEmpty())) {
            return NullNode.getInstance();
        }
        return value;
    }

    static String fieldLabel(String type, String field) {
        return TYPE_FIELD_LABELS.getOrDefault(type + "." + field, FIELD_LABELS.getOrDefault(field, field));
    }

    static String typeLabel(String type) {
        return ShopBlockType.byId(type).map(known -> known.label).orElse(type);
    }

    private static Map<String, JsonNode> blocksById(JsonNode page) {
        Map<String, JsonNode> blocks = new LinkedHashMap<>();
        page.path("blocks").forEach(block -> blocks.put(block.path("id").asText(), block));
        return blocks;
    }

    // Items of the common sequence that left the longest common order (LCS): only they moved,
    // so adding or removing an item does not report its neighbours as moved.
    static Set<String> moved(List<String> target, List<String> base) {
        int[][] length = new int[target.size() + 1][base.size() + 1];
        for (int i = target.size() - 1; i >= 0; i--) {
            for (int j = base.size() - 1; j >= 0; j--) {
                length[i][j] = target.get(i).equals(base.get(j)) ? length[i + 1][j + 1] + 1
                        : Math.max(length[i + 1][j], length[i][j + 1]);
            }
        }
        Set<String> stable = new HashSet<>();
        int i = 0;
        int j = 0;
        while (i < target.size() && j < base.size()) {
            if (target.get(i).equals(base.get(j))) {
                stable.add(target.get(i));
                i++;
                j++;
            } else if (length[i + 1][j] >= length[i][j + 1]) {
                i++;
            } else {
                j++;
            }
        }
        Set<String> moved = new LinkedHashSet<>(target);
        moved.removeAll(stable);
        return moved;
    }

    private static Long pageId(JsonNode page) {
        return page.hasNonNull("pageId") ? page.get("pageId").asLong() : null;
    }

    private static String name(JsonNode page) {
        return page.path("menuName").asText();
    }

    private static String segment(JsonNode page) {
        return page.path("segment").asText();
    }

    private static String text(JsonNode value) {
        return value == null || value.isNull() || value.asText().isEmpty() ? null : value.asText();
    }
}
