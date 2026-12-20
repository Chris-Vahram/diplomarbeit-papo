package at.papo.partnerportal.shop;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.StreamSupport;

// Read view of a whole shop state, either the assembled draft or a ShopSnapshot's content
// (unify-shop-publication Decision 1). Pages are in navigation order.
public record ShopState(JsonNode json) {

    public JsonNode theme() {
        return json.get("theme");
    }

    public List<JsonNode> pages() {
        return StreamSupport.stream(json.path("pages").spliterator(), false).toList();
    }

    public List<JsonNode> onlinePages() {
        return pages().stream().filter(page -> page.path("online").asBoolean()).toList();
    }

    public Optional<JsonNode> onlinePage(String segment) {
        return onlinePages().stream().filter(page -> page.path("segment").asText().equals(segment)).findFirst();
    }

    // The article-detail page needs an article and is reached from the catalogue.
    public List<JsonNode> navigation() {
        return onlinePages().stream().filter(page -> !ShopPageSlot.ARTICLE_DETAIL.name().equals(page.path("slot").asText()))
                .toList();
    }

    // First navigation page with an "Anfrageformular" block.
    public Optional<JsonNode> inquiryPage() {
        return navigation().stream()
                .filter(page -> page.path("blocks").findValuesAsText("type").contains(ShopBlockType.INQUIRY_FORM.id))
                .findFirst();
    }

    public static ShopPageSlot slot(JsonNode page) {
        return page.hasNonNull("slot") ? ShopPageSlot.valueOf(page.get("slot").asText()) : null;
    }

    public static JsonNode content(JsonNode page) {
        ObjectNode content = page.deepCopy();
        content.retain("blocks");
        return content;
    }

    // Draft and snapshot are equal when they differ at most in page ids: a page deleted and
    // re-created identically is no change for visitors (Decision 5).
    public boolean sameAs(ShopState other) {
        return withoutIds().equals(other.withoutIds());
    }

    private JsonNode withoutIds() {
        ObjectNode copy = json.deepCopy();
        List<JsonNode> pages = new ArrayList<>();
        copy.path("pages").forEach(page -> pages.add(((ObjectNode) page).without("pageId")));
        copy.putArray("pages").addAll(pages);
        return copy;
    }
}
