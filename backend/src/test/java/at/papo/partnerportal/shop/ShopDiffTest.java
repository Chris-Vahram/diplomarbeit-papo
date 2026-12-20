package at.papo.partnerportal.shop;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// add-shop-change-review Decision 2: diff between live snapshot and draft/submission.
class ShopDiffTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String A = "00000000-0000-4000-8000-00000000000a";
    private static final String B = "00000000-0000-4000-8000-00000000000b";
    private static final String C = "00000000-0000-4000-8000-00000000000c";

    private static ObjectNode state() {
        ObjectNode state = JSON.createObjectNode();
        ObjectNode theme = state.putObject("theme");
        ObjectNode colors = theme.putObject("colors");
        colors.put("primary", "#112233").put("accent", "#445566").put("background", "#ffffff")
                .put("surface", "#f0f0f0").put("text", "#111111");
        theme.put("headingFont", "inter").put("bodyFont", "inter");
        ArrayNode pages = state.putArray("pages");
        ObjectNode start = page(pages, 1, "START", "start", "Startseite");
        block(start, A, "heading-text").put("heading", "Willkommen").put("text", "Hallo");
        block(start, B, "image").put("imageId", 5).put("alt", "Werkstatt");
        block(start, C, "spacer").put("size", "medium");
        page(pages, 2, null, "ueber-uns", "Über uns");
        return state;
    }

    private static ObjectNode page(ArrayNode pages, long id, String slot, String segment, String name) {
        ObjectNode page = pages.addObject();
        page.put("pageId", id).put("kind", slot == null ? "FREE" : "MANDATORY").put("slot", slot)
                .put("segment", segment).put("menuName", name).put("position", pages.size() - 1)
                .put("online", true).putNull("seoTitle");
        page.putNull("seoDescription");
        page.putArray("blocks");
        return page;
    }

    private static ObjectNode block(ObjectNode page, String id, String type) {
        ObjectNode block = ((ArrayNode) page.get("blocks")).addObject();
        block.put("id", id).put("type", type);
        return block.putObject("config");
    }

    private static ObjectNode pageAt(ObjectNode state, int index) {
        return (ObjectNode) state.get("pages").get(index);
    }

    private static ObjectNode config(ObjectNode state, int page, int block) {
        return (ObjectNode) pageAt(state, page).get("blocks").get(block).get("config");
    }

    private static List<String> labels(ObjectNode base, ObjectNode target) {
        return ShopDiff.compute(new ShopState(base), new ShopState(target)).stream().map(ShopDiff.Entry::label).toList();
    }

    @Test
    void equalStatesHaveNoEntries() {
        assertTrue(ShopDiff.compute(new ShopState(state()), new ShopState(state())).isEmpty());
    }

    @Test
    void changedFieldIsLabelledInGermanAndCarriesTheBlock() {
        ObjectNode target = state();
        config(target, 0, 0).put("heading", "Grüß Gott");
        List<ShopDiff.Entry> entries = ShopDiff.compute(new ShopState(state()), new ShopState(target));
        assertEquals(1, entries.size());
        ShopDiff.Entry entry = entries.get(0);
        assertEquals("Startseite: Überschrift geändert", entry.label());
        assertEquals(ShopDiff.Area.BLOCK, entry.area());
        assertEquals(ShopDiff.Kind.CHANGED, entry.kind());
        assertEquals(A, entry.blockId());
        assertEquals("start", entry.segment());
    }

    @Test
    void imageReplacedRemovedAndEmptyTextCountsAsMissing() {
        ObjectNode target = state();
        config(target, 0, 1).put("imageId", 6);
        assertEquals(List.of("Startseite: Bild ersetzt"), labels(state(), target));

        config(target, 0, 1).remove("imageId");
        assertEquals(List.of("Startseite: Bild entfernt"), labels(state(), target));

        ObjectNode base = state();
        config(base, 0, 0).put("heading", "");
        ObjectNode same = state();
        config(same, 0, 0).remove("heading");
        assertTrue(labels(base, same).isEmpty());
    }

    @Test
    void addedRemovedAndMovedBlocks() {
        ObjectNode target = state();
        ArrayNode blocks = (ArrayNode) pageAt(target, 0).get("blocks");
        // Spacer to the top, image removed, new contact block at the end.
        ObjectNode spacer = (ObjectNode) blocks.remove(2);
        blocks.remove(1);
        blocks.insert(0, spacer);
        block(pageAt(target, 0), "00000000-0000-4000-8000-00000000000d", "contact-person").put("name", "Maria");

        List<String> labels = labels(state(), target);
        assertTrue(labels.contains("Startseite: Abschnitt „Abstand/Trennlinie“ verschoben"), labels.toString());
        assertTrue(labels.contains("Startseite: Abschnitt „Bild“ entfernt"), labels.toString());
        assertTrue(labels.contains("Startseite: Abschnitt „Ansprechpartner“ hinzugefügt"), labels.toString());
        // The heading block kept its relative order and is not reported.
        assertFalse(labels.stream().anyMatch(label -> label.contains("Überschrift + Text")), labels.toString());
        assertEquals(3, labels.size());
    }

    @Test
    void removingOneBlockDoesNotMoveItsNeighbours() {
        ObjectNode target = state();
        ((ArrayNode) pageAt(target, 0).get("blocks")).remove(0);
        assertEquals(List.of("Startseite: Abschnitt „Überschrift + Text“ entfernt"), labels(state(), target));
    }

    @Test
    void pageMetadataAndPageAddedRemovedMoved() {
        ObjectNode target = state();
        ObjectNode about = pageAt(target, 1);
        about.put("menuName", "Wir").put("segment", "wir").put("online", false).put("seoTitle", "Über uns");
        assertEquals(List.of("Wir: Menüname geändert", "Wir: Seitenadresse geändert", "Wir: offline geschaltet",
                "Wir: Titel für Suchmaschinen geändert"), labels(state(), target));

        ObjectNode added = state();
        page((ArrayNode) added.get("pages"), 3, null, "kontakt", "Kontakt");
        assertEquals(List.of("Neue Seite „Kontakt“"), labels(state(), added));
        assertEquals(List.of("Seite „Kontakt“ gelöscht"), labels(added, state()));

        ObjectNode reordered = state();
        ArrayNode pages = (ArrayNode) reordered.get("pages");
        pages.insert(0, pages.remove(1));
        List<ShopDiff.Entry> moved = ShopDiff.compute(new ShopState(state()), new ShopState(reordered));
        assertEquals(1, moved.size());
        assertEquals(ShopDiff.Kind.MOVED, moved.get(0).kind());
    }

    @Test
    void recreatedPageWithNewIdIsMatchedByAddress() {
        ObjectNode target = state();
        pageAt(target, 1).put("pageId", 99);
        assertTrue(labels(state(), target).isEmpty());
    }

    @Test
    void themeChanges() {
        ObjectNode target = state();
        ObjectNode theme = (ObjectNode) target.get("theme");
        ((ObjectNode) theme.get("colors")).put("primary", "#000000");
        theme.put("bodyFont", "lora").put("form", "handwerk");
        assertEquals(List.of("Design: Hauptfarbe geändert", "Design: Schrift des Fließtexts geändert",
                "Design: Form geändert"), labels(state(), target));

        // No "form" means "klar".
        ObjectNode klar = state();
        ((ObjectNode) klar.get("theme")).put("form", "klar");
        assertTrue(labels(state(), klar).isEmpty());
    }

    @Test
    void policyRequiresReviewForEveryEntryWithoutFreePoint() {
        ObjectNode target = state();
        config(target, 0, 0).put("heading", "Neu");
        List<ShopDiff.Entry> entries = ShopDiff.compute(new ShopState(state()), new ShopState(target));
        ShopPermissionPolicy unassigned = (shop, entry) -> Optional.empty();
        assertTrue(unassigned.requiresReview(null, entries));
        assertFalse(unassigned.requiresReview(null, List.of()));

        ShopPermissionPolicy free = (shop, entry) -> Optional.of(ShopPermissionPolicy.Mode.FREE);
        assertFalse(free.requiresReview(null, entries));
        ShopPermissionPolicy mixed = (shop, entry) -> entry.field() != null && entry.field().equals("heading")
                ? Optional.of(ShopPermissionPolicy.Mode.FREE) : Optional.empty();
        config(target, 0, 0).put("text", "Anders");
        assertTrue(mixed.requiresReview(null, ShopDiff.compute(new ShopState(state()), new ShopState(target))));
    }
}
