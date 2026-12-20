package at.papo.partnerportal.shop;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

// Draft theme for the editor's "Design" tab, with the curated font list to choose from.
// revision: only on the answer to a draft save.
public record ShopThemeDto(JsonNode draft, long version, List<Font> fonts, ShopDraftRevision revision) {

    public record Font(String id, String family) {
    }
}
