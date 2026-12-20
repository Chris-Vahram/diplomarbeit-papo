import { resolveImageUrl } from "../lib/product-images.js";
import { BLOCK_TYPES } from "./block-schema.js";

const PLACEHOLDER = /\{([^{}\n]{1,40})\}/g;

// {Partnername}, {E-Mail}, {Telefon}, {Ort} with the partner's master data (shop-permissions
// "Placeholders"), like the server does for visitors. keep: editable fields per block type that
// keep the placeholder (in-place editing must not lose it); null = fill every text.
export function fillPlaceholders(blocks, values, keep = null) {
  if (!values) return blocks;
  const fill = (text) => text.replace(PLACEHOLDER, (match, name) => (name in values ? values[name] : match));
  return blocks.map((block) => {
    const kept = keep?.[block.type] ?? [];
    const config = { ...block.config };
    for (const field of BLOCK_TYPES[block.type]?.fields ?? []) {
      if (field.kind === "text" && typeof config[field.name] === "string" && !kept.includes(field.name)) {
        config[field.name] = fill(config[field.name]);
      }
    }
    return { ...block, config };
  });
}

// Data for one shop.html?preview frame (shop-app.js renderPreview). Shared by the builder's
// live preview and the page thumbnails on "Mein Webshop", so both render identically.
//
// preview: ShopPreviewDto, theme: theme draft, pages: page list (ShopPageDto[]), page: the
// page shown, blocks: its draft blocks; assetUrls/imageUrls: object URLs (see below).
// markers: design assistant markers per block id (builder only).
// editable: { structure, fields } from GET /partner/shop/editable; the preview tools offer only
// those actions and in-place texts (builder only, null = everything).
export function previewPayload({ preview, theme, pages, page, blocks, assetUrls = {}, imageUrls = {}, selectedBlockId = null,
  markers = {}, editable = null }) {
  // Navigation from the editor's own page list, so renamed or reordered pages show at once.
  const items = pages
    .filter((candidate) => candidate.online && candidate.slot !== "ARTICLE_DETAIL")
    .map((candidate) => ({
      segment: candidate.segment,
      menuName: candidate.menuName,
      path: candidate.slot === "HOME" ? "" : candidate.segment,
    }));
  return {
    shop: preview.shop,
    theme,
    navigation: { ...preview.navigation, items },
    page: {
      menuName: page.menuName,
      path: page.slot === "HOME" ? "" : page.slot === "ARTICLE_DETAIL" ? "artikel" : page.segment,
      blocks,
    },
    article: page.slot === "ARTICLE_DETAIL" ? preview.articles[0] ?? null : null,
    articles: preview.articles,
    assetUrls,
    imageUrls,
    selectedBlockId,
    markers,
    editable,
  };
}

export function postPreview(frame, payload) {
  frame.contentWindow?.postMessage({ type: "papo-shop-preview", payload }, location.origin);
}

// Article images of a not yet public shop come through the portal and need object URLs.
export async function articleImageUrls(articles) {
  const urls = [...new Set(articles.map((article) => article.imageUrl).filter((url) => url?.startsWith("/product-images/")))];
  const resolved = {};
  await Promise.all(
    urls.map(async (url) => {
      try {
        resolved[url] = await resolveImageUrl(url);
      } catch {
        // Missing image: the card shows its placeholder.
      }
    }),
  );
  return resolved;
}

// Ids of the shop's own images; template photos ("vorlage:<name>") load from their public URL.
export function imageIds(blocks) {
  return [...new Set(blocks.flatMap((block) => [block.config?.imageId, block.config?.logoId])
    .filter((id) => id && !String(id).startsWith("vorlage:")))];
}
