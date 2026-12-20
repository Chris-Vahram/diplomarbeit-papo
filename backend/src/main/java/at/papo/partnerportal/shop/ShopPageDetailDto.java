package at.papo.partnerportal.shop;

import com.fasterxml.jackson.databind.JsonNode;

// One page for the editor: settings and draft content. revision: only on a create.
public record ShopPageDetailDto(ShopPageDto page, JsonNode draft, ShopDraftRevision revision) {
}
