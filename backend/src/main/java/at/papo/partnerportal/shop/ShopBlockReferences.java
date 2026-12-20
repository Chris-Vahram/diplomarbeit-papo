package at.papo.partnerportal.shop;

// Shop-specific checks for ids and segments inside block configurations.
public interface ShopBlockReferences {

    // Image fields reference the shop's own uploaded ShopAssets.
    boolean isOwnAsset(long assetId);

    // A bundled sample photo ("vorlage:<name>") of a template block the company sets and the
    // draft has not stored yet; stored drafts only hold own assets (copied on save).
    default boolean isTemplateImage(String name) {
        return false;
    }

    boolean categoryExists(long categoryId);

    boolean isCatalogueArticle(long articleId);

    // Link target: an online designable page other than the article-detail template.
    boolean isLinkablePage(String segment);
}
