package at.papo.partnerportal.shop;

import java.util.List;

// Designable draft pages in navigation order plus the limits ("4 von 6 Seiten online").
// setupNeeded: the builder opens "Shop einrichten" first. draftRevision: shop-draft version to
// send with publication; draftChanged: draft differs from the live shop; restorable: a previous
// state exists. revision: only on the answer to a draft change.
public record ShopPageListDto(List<ShopPageDto> pages, long onlineCount, int maxOnline, long pageCount, int maxPages,
                              boolean setupNeeded, long draftRevision, boolean draftChanged, boolean restorable,
                              ShopDraftRevision revision) {
}
