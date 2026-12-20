package at.papo.partnerportal.shop;

// Shop-draft version around one draft save (unify-shop-publication Decision 3). The editor
// adopts after only while before equals the value it knew; otherwise another tab saved in
// between and the editor keeps its old value, so publication is refused until it reloads.
public record ShopDraftRevision(long before, long after) {
}
