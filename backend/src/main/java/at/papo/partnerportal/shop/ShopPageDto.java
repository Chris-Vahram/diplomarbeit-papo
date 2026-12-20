package at.papo.partnerportal.shop;

import java.time.Instant;

// Editor view of one draft page (no content). revision: only on the answer to a draft save.
public record ShopPageDto(
        Long id,
        ShopPageKind kind,
        ShopPageSlot slot,
        String segment,
        String menuName,
        int position,
        boolean online,
        String seoTitle,
        String seoDescription,
        long version,
        Instant updatedAt,
        ShopDraftRevision revision
) {
    static ShopPageDto from(ShopPage page) {
        return from(page, null);
    }

    static ShopPageDto from(ShopPage page, ShopDraftRevision revision) {
        return new ShopPageDto(page.id, page.kind, page.slot, page.segment, page.menuName, page.position,
                page.online, page.seoTitle, page.seoDescription, page.version, page.updatedAt, revision);
    }
}
