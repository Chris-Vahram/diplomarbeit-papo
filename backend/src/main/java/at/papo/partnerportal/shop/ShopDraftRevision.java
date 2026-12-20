package at.papo.partnerportal.shop;

// Shop-draft version around one draft save (unify-shop-publication Decision 3). The editor
// adopts after only while before equals the value it knew; otherwise another tab saved in
// between and the editor keeps its old value, so publication is refused until it reloads.
// A save raises the revision at most once; when it raised it, before is the value right
// below the new one, not the one read at the start, which a parallel save may have passed.
public record ShopDraftRevision(long before, long after) {

    static ShopDraftRevision since(long read, long current) {
        return new ShopDraftRevision(current == read ? read : current - 1, current);
    }
}
