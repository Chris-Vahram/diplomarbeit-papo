package at.papo.partnerportal.shop;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.partner.Partner;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static at.papo.partnerportal.shop.ShopPermissionPoint.ARTICLES;
import static at.papo.partnerportal.shop.ShopPermissionPoint.BLOCK_COLORS;
import static at.papo.partnerportal.shop.ShopPermissionPoint.COLORS;
import static at.papo.partnerportal.shop.ShopPermissionPoint.CONTACT;
import static at.papo.partnerportal.shop.ShopPermissionPoint.FONTS;
import static at.papo.partnerportal.shop.ShopPermissionPoint.FORM;
import static at.papo.partnerportal.shop.ShopPermissionPoint.INQUIRY_FORM;
import static at.papo.partnerportal.shop.ShopPermissionPoint.NAVIGATION;
import static at.papo.partnerportal.shop.ShopPermissionPoint.SEO;
import static at.papo.partnerportal.shop.ShopPermissionPoint.STRUCTURE;

// Effective shop (shop-permissions spec "Effective shop resolution", endkundenshop-basic-mode
// Decision 3): resolved from the partner's values and the company's permission matrix on every
// read. Locking is non-destructive: drafts and snapshots keep the partner's values, the resolver
// replaces locked points by the company default. Used by the public read, the builder (page
// detail, theme, page list) and the review view; also merges editor saves back into the draft
// so locked values of the partner are kept for a later unlock (Decision 4).
@ApplicationScoped
public class ShopResolver {

    static final String LOCKED = "Diese Einstellung legt Ihr Unternehmen fest.";
    static final List<String> PLACEHOLDERS = List.of("Partnername", "E-Mail", "Telefon", "Ort");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([^{}\\n]{1,40})}");
    // Block of the inquiry form the company switches on while it sets the structure.
    static final String INQUIRY_KEY = "anfrage";
    private static final int DEFAULT_FEATURED = 3;

    @Inject
    ObjectMapper objectMapper;

    @Inject
    ShopTemplateCatalog templateCatalog;

    @Inject
    ShopCatalogService catalogService;

    private JsonNode baseTheme;

    @PostConstruct
    void load() {
        try (InputStream in = Thread.currentThread().getContextClassLoader()
                .getResourceAsStream(ShopTemplateCatalog.DIR + "theme.json")) {
            baseTheme = objectMapper.readTree(in);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    JsonNode baseTheme() {
        return baseTheme;
    }

    public ShopPermissions permissions(CompanyProfile company) {
        return permissions(ShopSettings.forCompany(company));
    }

    ShopPermissions permissions(ShopSettings settings) {
        return ShopPermissions.stored(settings.permissions, baseTheme, this::read);
    }

    ShopPermissions parse(JsonNode request) {
        return ShopPermissions.parse(request, baseTheme,
                (slot, id) -> templateCatalog.find(id, slot).isPresent());
    }

    // ---- Whole states ------------------------------------------------------------------

    // As visitors see it: placeholders filled, free pages over the maximum offline.
    public ShopState visitorState(PartnerShop shop, ShopState state) {
        return resolve(shop, permissions(shop.partner.company), state, true);
    }

    // As the builder shows it: like visitors, but placeholders stay so in-place editing keeps them.
    public ShopState editorState(PartnerShop shop, ShopState state) {
        return resolve(shop, permissions(shop.partner.company), state, false);
    }

    ShopState resolve(PartnerShop shop, ShopPermissions permissions, ShopState state, boolean visitors) {
        ObjectNode json = state.json().deepCopy();
        json.set("theme", theme(permissions, state.theme()));
        Context context = new Context(shop.partner);
        List<ObjectNode> pages = new ArrayList<>();
        json.path("pages").forEach(page -> pages.add((ObjectNode) page));
        int freeOnline = 0;
        for (ObjectNode page : pages) {
            ShopPageSlot slot = ShopState.slot(page);
            if (slot == null && page.path("online").asBoolean() && ++freeOnline > permissions.freePagesMax) {
                page.put("online", false);
            }
            if (permissions.locked(NAVIGATION) && slot != null) {
                page.put("menuName", slot.menuName);
            }
            if (permissions.locked(SEO)) {
                page.putNull("seoTitle");
                page.putNull("seoDescription");
            }
            ArrayNode blocks = blocks(permissions, slot, page.path("blocks"), context);
            page.set("blocks", visitors ? fill(blocks, placeholders(shop.partner)) : blocks);
        }
        if (permissions.locked(NAVIGATION)) {
            // Mandatory pages first in their fixed order, then free pages as the partner placed them.
            pages.sort(Comparator.comparingInt(page -> {
                ShopPageSlot slot = ShopState.slot(page);
                return slot == null ? Integer.MAX_VALUE : slot.ordinal();
            }));
            ArrayNode ordered = json.putArray("pages");
            int position = 0;
            for (ObjectNode page : pages) {
                page.put("position", position++);
                ordered.add(page);
            }
        }
        return new ShopState(json);
    }

    // Free page over the company's maximum: kept in the draft, offline in the effective shop.
    Set<Long> overMaximum(PartnerShop shop, ShopPermissions permissions) {
        Set<Long> ids = new HashSet<>();
        int online = 0;
        for (ShopPage page : ShopPageService.designablePages(shop)) {
            if (page.kind == ShopPageKind.FREE && page.online && ++online > permissions.freePagesMax) {
                ids.add(page.id);
            }
        }
        return ids;
    }

    // ---- Theme -------------------------------------------------------------------------

    ObjectNode theme(ShopPermissions permissions, JsonNode stored) {
        ObjectNode theme = stored == null || !stored.isObject() ? permissions.defaultTheme() : (ObjectNode) stored.deepCopy();
        ObjectNode defaults = permissions.defaultTheme();
        if (permissions.locked(FORM)) {
            theme.put("form", defaults.get("form").asText());
        }
        if (permissions.locked(COLORS)) {
            theme.set("colors", defaults.get("colors"));
        }
        if (permissions.locked(FONTS)) {
            theme.put("headingFont", defaults.get("headingFont").asText());
            theme.put("bodyFont", defaults.get("bodyFont").asText());
        }
        return theme;
    }

    // Editable parts of the incoming theme over the stored one; locked parts stay as stored.
    ObjectNode mergeTheme(ShopPermissions permissions, JsonNode stored, JsonNode incoming) {
        ObjectNode merged = (ObjectNode) stored.deepCopy();
        if (permissions.editable(FORM)) {
            if (incoming.has("form")) {
                merged.set("form", incoming.get("form"));
            } else {
                merged.remove("form");
            }
        }
        if (permissions.editable(COLORS)) {
            merged.set("colors", incoming.get("colors"));
        }
        if (permissions.editable(FONTS)) {
            merged.set("headingFont", incoming.get("headingFont"));
            merged.set("bodyFont", incoming.get("bodyFont"));
        }
        return merged;
    }

    // ---- Blocks of one page ------------------------------------------------------------

    // Effective blocks of one page for the builder (no placeholders filled).
    ArrayNode blocks(PartnerShop shop, ShopPermissions permissions, ShopPageSlot slot, JsonNode blocks) {
        return blocks(permissions, slot, blocks, new Context(shop.partner));
    }

    private ArrayNode blocks(ShopPermissions permissions, ShopPageSlot slot, JsonNode draft, Context context) {
        ArrayNode result = JsonNodeFactory.instance.arrayNode();
        Map<String, JsonNode> templateBlocks = templateBlocks(permissions, slot);
        if (structureLocked(permissions, slot)) {
            Map<String, JsonNode> matched = match(templateBlocks, draft);
            for (JsonNode template : templateBlocks.values()) {
                result.add(block(permissions, template, matched.get(template.get("key").asText())));
            }
            // Inquiry forms the partner may add themselves stay visible in a locked structure.
            if (permissions.editable(INQUIRY_FORM)) {
                Set<JsonNode> used = identitySet(matched.values());
                for (JsonNode own : draft) {
                    if (!used.contains(own) && isInquiry(own)) {
                        result.add(block(permissions, null, own));
                    }
                }
            }
        } else {
            boolean hasInquiry = false;
            for (JsonNode own : draft) {
                JsonNode template = own.hasNonNull("key") ? templateBlocks.get(own.get("key").asText()) : null;
                result.add(block(permissions, template != null && sameType(own, template) ? template : null, own));
                hasInquiry |= isInquiry(own);
            }
            // The company's inquiry form appears on the Startseite whatever the structure lock.
            JsonNode inquiry = templateBlocks.get(INQUIRY_KEY);
            if (inquiry != null && !hasInquiry) {
                result.add(block(permissions, inquiry, null));
            }
        }
        ArrayNode effective = JsonNodeFactory.instance.arrayNode();
        for (JsonNode block : result) {
            if (ShopBlockType.INQUIRY_FORM.id.equals(block.path("type").asText())
                    && permissions.locked(INQUIRY_FORM) && !permissions.inquiryForm) {
                continue;
            }
            effective.add(atomic(permissions, (ObjectNode) block, context));
        }
        return effective;
    }

    static boolean structureLocked(ShopPermissions permissions, ShopPageSlot slot) {
        return slot != null && slot.kind == ShopPageKind.MANDATORY && permissions.locked(STRUCTURE);
    }

    // The default template's blocks of a mandatory page by key, with deterministic ids for the
    // builder; plus the inquiry form at the end of the Startseite if the company switched it on.
    Map<String, JsonNode> templateBlocks(ShopPermissions permissions, ShopPageSlot slot) {
        Map<String, JsonNode> blocks = new LinkedHashMap<>();
        if (slot == null || slot.kind != ShopPageKind.MANDATORY) {
            return blocks;
        }
        templateCatalog.find(permissions.template(slot), slot).ifPresent(template -> {
            for (JsonNode block : template.blocks()) {
                if (block.hasNonNull("key")) {
                    ObjectNode copy = block.deepCopy();
                    copy.put("id", keyId(slot, block.get("key").asText()));
                    blocks.put(block.get("key").asText(), copy);
                }
            }
        });
        if (slot == ShopPageSlot.HOME && permissions.locked(INQUIRY_FORM) && permissions.inquiryForm
                && !blocks.containsKey(INQUIRY_KEY)) {
            ObjectNode inquiry = JsonNodeFactory.instance.objectNode();
            inquiry.put("id", keyId(slot, INQUIRY_KEY));
            inquiry.put("key", INQUIRY_KEY);
            inquiry.put("type", ShopBlockType.INQUIRY_FORM.id);
            ObjectNode config = inquiry.putObject("config");
            config.put("heading", "Ihre Anfrage");
            config.put("text", "Sie suchen einen Artikel oder brauchen ein Angebot? Schreiben Sie uns.");
            blocks.put(INQUIRY_KEY, inquiry);
        }
        return blocks;
    }

    // The partner's block for each template block of a locked structure: first by key and type;
    // then, for drafts from before template keys or from another template, the first block of the
    // same type whose key is none of the template's, in page order. A block with a template key
    // but another type is never matched and stays in the draft unchanged.
    static Map<String, JsonNode> match(Map<String, JsonNode> templates, JsonNode draft) {
        Map<String, JsonNode> matched = new HashMap<>();
        Set<JsonNode> used = identitySet(List.of());
        Map<String, JsonNode> byKey = byKey(draft);
        templates.forEach((key, template) -> {
            JsonNode own = byKey.get(key);
            if (own != null && sameType(own, template)) {
                matched.put(key, own);
                used.add(own);
            }
        });
        templates.forEach((key, template) -> {
            if (matched.containsKey(key)) {
                return;
            }
            for (JsonNode own : draft) {
                boolean foreignKey = !own.hasNonNull("key") || !templates.containsKey(own.get("key").asText());
                if (!used.contains(own) && foreignKey && sameType(own, template)) {
                    matched.put(key, own);
                    used.add(own);
                    return;
                }
            }
        });
        return matched;
    }

    private static Set<JsonNode> identitySet(java.util.Collection<JsonNode> blocks) {
        Set<JsonNode> set = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        set.addAll(blocks);
        return set;
    }

    private static boolean isInquiry(JsonNode block) {
        return ShopBlockType.INQUIRY_FORM.id.equals(block.path("type").asText());
    }

    // Stable block id of a template block in a locked structure, valid as a UUID.
    static String keyId(ShopPageSlot slot, String key) {
        return UUID.nameUUIDFromBytes(("papo-vorlage:" + slot.name() + ":" + key).getBytes(StandardCharsets.UTF_8))
                .toString();
    }

    // template: default template block with the same key (may be null); own: the partner's block
    // (null while not materialised). Locked fields come from the template, editable ones from the
    // partner's block or, while there is none, from the template.
    private ObjectNode block(ShopPermissions permissions, JsonNode template, JsonNode own) {
        JsonNode base = own != null ? own : template;
        ObjectNode block = JsonNodeFactory.instance.objectNode();
        block.put("id", base.get("id").asText());
        if (base.hasNonNull("key")) {
            block.put("key", base.get("key").asText());
        }
        block.put("type", base.get("type").asText());
        ObjectNode config = block.putObject("config");
        ShopBlockType type = ShopBlockType.byId(base.get("type").asText()).orElse(null);
        if (type == null) {
            config.setAll((ObjectNode) base.path("config").deepCopy());
            return block;
        }
        for (ShopBlockField field : type.fields.values()) {
            ShopPermissionPoint point = ShopPermissionPoint.ofBlockField(type, field);
            JsonNode source = permissions.locked(point) || own == null ? template : own;
            JsonNode value = source == null ? null : source.path("config").get(field.name());
            if (value != null && !value.isNull()) {
                config.set(field.name(), value.deepCopy());
            }
        }
        return block;
    }

    // Rules of the points whose default is not a template value.
    private ObjectNode atomic(ShopPermissions permissions, ObjectNode block, Context context) {
        ObjectNode config = (ObjectNode) block.get("config");
        String type = block.path("type").asText();
        if (permissions.locked(BLOCK_COLORS)) {
            config.remove("colors");
        }
        if (permissions.locked(ARTICLES)) {
            if (type.equals(ShopBlockType.ARTICLE_GRID.id)) {
                config.remove("categoryId");
            }
            if (type.equals(ShopBlockType.FEATURED_ARTICLES.id)) {
                ArrayNode ids = config.putArray("articleIds");
                context.featured().forEach(ids::add);
            }
        }
        if (permissions.locked(CONTACT) && type.equals(ShopBlockType.CONTACT_PERSON.id)) {
            Partner partner = context.partner;
            config.put("name", partner.displayName());
            putOrRemove(config, "email", partner.email);
            putOrRemove(config, "phone", partner.phone);
            config.remove("role");
        }
        return block;
    }

    private static void putOrRemove(ObjectNode config, String field, String value) {
        if (value == null || value.isBlank()) {
            config.remove(field);
        } else {
            config.put(field, value.strip());
        }
    }

    // ---- Merging an editor save into the draft ------------------------------------------

    // incoming: the builder's blocks of one page (effective view plus the partner's edits, already
    // checked against locked points). Editable fields go into the draft; locked fields keep the
    // partner's stored values. In a locked structure blocks are matched by key and missing
    // template blocks are materialised; other draft blocks stay for a later unlock. Blocks the
    // effective view hid (inquiry form switched off) are kept as well.
    ArrayNode merge(PartnerShop shop, ShopPermissions permissions, ShopPageSlot slot, JsonNode stored,
                    JsonNode incoming, Set<String> visibleIds, ImageCopier images) {
        Map<String, JsonNode> storedById = new HashMap<>();
        stored.forEach(block -> storedById.put(block.path("id").asText(), block));
        if (structureLocked(permissions, slot)) {
            return mergeLocked(permissions, slot, stored, storedById, incoming, images);
        }
        Map<JsonNode, ObjectNode> updated = new LinkedHashMap<>();
        List<ObjectNode> added = new ArrayList<>();
        for (JsonNode block : incoming) {
            JsonNode own = storedById.get(block.path("id").asText());
            if (own != null) {
                updated.put(own, mergeBlock(permissions, own, block, false));
            } else {
                added.add((ObjectNode) block.deepCopy());
            }
        }
        List<JsonNode> ordered = new ArrayList<>();
        for (JsonNode block : incoming) {
            JsonNode own = storedById.get(block.path("id").asText());
            ordered.add(own != null ? updated.get(own) : added.remove(0));
        }
        // Hidden draft blocks keep their place as far as possible.
        int index = 0;
        for (JsonNode block : stored) {
            if (!visibleIds.contains(block.path("id").asText())) {
                ordered.add(Math.min(index, ordered.size()), block.deepCopy());
            }
            index++;
        }
        ArrayNode result = JsonNodeFactory.instance.arrayNode();
        ordered.forEach(result::add);
        result.forEach(block -> images.copy((ObjectNode) block));
        return result;
    }

    // Locked structure: the builder shows the partner's matched blocks under their own ids and
    // missing template blocks under their key ids. Matched blocks are updated in place and get
    // the template key (drafts from before keys); missing template blocks are materialised with
    // their key. Every other draft block stays unchanged for a later unlock; one that carried a
    // template key of another type gives up the key, so keys stay unique on the page.
    private ArrayNode mergeLocked(ShopPermissions permissions, ShopPageSlot slot, JsonNode stored,
                                  Map<String, JsonNode> storedById, JsonNode incoming, ImageCopier images) {
        Map<String, JsonNode> templates = templateBlocks(permissions, slot);
        Map<JsonNode, String> keyOf = new IdentityHashMap<>();
        match(templates, stored).forEach((key, own) -> keyOf.put(own, key));
        Map<JsonNode, ObjectNode> updated = new IdentityHashMap<>();
        List<ObjectNode> added = new ArrayList<>();
        Set<String> assigned = new HashSet<>();
        for (JsonNode block : incoming) {
            JsonNode own = storedById.get(block.path("id").asText());
            if (own != null) {
                ObjectNode merged = mergeBlock(permissions, own, block, true);
                String key = keyOf.get(own);
                if (key != null) {
                    merged.put("key", key);
                    assigned.add(key);
                }
                updated.put(own, merged);
                continue;
            }
            JsonNode template = block.hasNonNull("key") ? templates.get(block.get("key").asText()) : null;
            if (template != null) {
                added.add(mergeBlock(permissions, withId(template, block), block, true));
                assigned.add(template.get("key").asText());
            } else {
                // Only an inquiry form the partner may add gets here (checked against the view).
                ObjectNode fresh = (ObjectNode) block.deepCopy();
                fresh.remove("key");
                added.add(fresh);
            }
        }
        ArrayNode result = JsonNodeFactory.instance.arrayNode();
        for (JsonNode block : stored) {
            ObjectNode next = updated.containsKey(block) ? updated.get(block) : (ObjectNode) block.deepCopy();
            if (!updated.containsKey(block) && next.hasNonNull("key") && assigned.contains(next.get("key").asText())) {
                next.remove("key");
            }
            result.add(next);
        }
        added.forEach(result::add);
        result.forEach(block -> images.copy((ObjectNode) block));
        return result;
    }

    private static ObjectNode withId(JsonNode template, JsonNode block) {
        ObjectNode copy = template.deepCopy();
        copy.put("id", block.path("id").asText());
        return copy;
    }

    // keepOwn: a block of another type under the same id never replaces the partner's block
    // (locked structure); otherwise the incoming block wins as before.
    private ObjectNode mergeBlock(ShopPermissions permissions, JsonNode own, JsonNode incoming, boolean keepOwn) {
        ObjectNode merged = own.deepCopy();
        ShopBlockType type = ShopBlockType.byId(own.path("type").asText()).orElse(null);
        if (type == null || !sameType(own, incoming)) {
            return keepOwn ? merged : (ObjectNode) incoming.deepCopy();
        }
        ObjectNode config = merged.with("config");
        for (ShopBlockField field : type.fields.values()) {
            if (permissions.locked(ShopPermissionPoint.ofBlockField(type, field))) {
                continue;
            }
            JsonNode value = incoming.path("config").get(field.name());
            if (value == null) {
                config.remove(field.name());
            } else {
                config.set(field.name(), value.deepCopy());
            }
        }
        return merged;
    }

    // Sample photos of a template ("vorlage:<name>") become the shop's own images before storing.
    public interface ImageCopier {
        void copy(ObjectNode block);
    }

    // ---- Placeholders ------------------------------------------------------------------

    public static Map<String, String> placeholders(Partner partner) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("Partnername", partner.displayName());
        values.put("E-Mail", blankToEmpty(partner.email));
        values.put("Telefon", blankToEmpty(partner.phone));
        values.put("Ort", partner.address == null ? "" : blankToEmpty(partner.address.city));
        return values;
    }

    private static String blankToEmpty(String value) {
        return value == null ? "" : value.strip();
    }

    // Text fields with placeholders replaced; the renderer escapes the result like any text.
    static ArrayNode fill(ArrayNode blocks, Map<String, String> values) {
        for (JsonNode block : blocks) {
            ShopBlockType type = ShopBlockType.byId(block.path("type").asText()).orElse(null);
            if (type == null || !(block.get("config") instanceof ObjectNode config)) {
                continue;
            }
            for (ShopBlockField field : type.fields.values()) {
                JsonNode value = config.get(field.name());
                if (field.kind() == ShopBlockField.Kind.TEXT && value != null && value.isTextual()) {
                    String filled = fill(value.asText(), values);
                    if (filled.isBlank()) {
                        config.remove(field.name());
                    } else {
                        config.put(field.name(), filled);
                    }
                }
            }
        }
        return blocks;
    }

    static String fill(String text, Map<String, String> values) {
        Matcher matcher = PLACEHOLDER.matcher(text);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String value = values.get(matcher.group(1));
            matcher.appendReplacement(result, Matcher.quoteReplacement(value == null ? matcher.group() : value));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    // Unknown placeholders are refused on save with their name (shop-permissions spec).
    static void requireKnownPlaceholders(JsonNode blocks) {
        for (JsonNode block : blocks) {
            ShopBlockType type = ShopBlockType.byId(block.path("type").asText()).orElse(null);
            if (type == null) {
                continue;
            }
            for (ShopBlockField field : type.fields.values()) {
                JsonNode value = block.path("config").get(field.name());
                if (field.kind() != ShopBlockField.Kind.TEXT || value == null || !value.isTextual()) {
                    continue;
                }
                Matcher matcher = PLACEHOLDER.matcher(value.asText());
                while (matcher.find()) {
                    if (!PLACEHOLDERS.contains(matcher.group(1))) {
                        throw new ApiException(400, "Den Platzhalter „" + matcher.group() + "“ gibt es nicht. Möglich sind "
                                + "{Partnername}, {E-Mail}, {Telefon} und {Ort}.");
                    }
                }
            }
        }
    }

    // ---- Helpers -----------------------------------------------------------------------

    private static boolean sameType(JsonNode first, JsonNode second) {
        return first.path("type").asText().equals(second.path("type").asText());
    }

    private static Map<String, JsonNode> byKey(JsonNode blocks) {
        Map<String, JsonNode> byKey = new LinkedHashMap<>();
        for (JsonNode block : blocks) {
            if (block.hasNonNull("key")) {
                byKey.putIfAbsent(block.get("key").asText(), block);
            }
        }
        return byKey;
    }

    private JsonNode read(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException(exception);
        }
    }

    // Per resolution: the partner and, loaded once when needed, the first catalogue articles.
    private final class Context {
        final Partner partner;
        private List<Long> featured;

        Context(Partner partner) {
            this.partner = partner;
        }

        List<Long> featured() {
            if (featured == null) {
                featured = catalogService.articles(partner).stream().limit(DEFAULT_FEATURED)
                        .map(product -> product.id).toList();
            }
            return featured;
        }
    }
}
