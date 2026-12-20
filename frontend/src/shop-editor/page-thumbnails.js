import { apiFetch } from "../lib/api.js";
import { escapeHtml } from "../lib/html.js";
import { assetObjectUrl } from "./asset-library.js";
import { articleImageUrls, fillPlaceholders, imageIds, postPreview, previewPayload } from "./preview-payload.js";

// Page overview of "Mein Webshop": one miniature per designable page, rendered by the shop
// itself (shop.html?preview, scaled down) with the current editing state, plus
// "Shop bearbeiten". A miniature opens the full-screen builder on that page.
// Under the company's shop settings (shop-builder spec) pages without anything the partner may
// change get no miniature; if nothing at all is editable there is no builder, only a preview of
// every page (dispatches "shop-editable" with GET /partner/shop/editable once loaded).

const COMPANY_HINT = "Weitere Gestaltung legt Ihr Unternehmen fest.";

// The page has a section with an editable field, or its sections or settings may change.
function hasEditable(detail, editable) {
  if (editable.structure || editable.navigation || editable.seo) return true;
  if (detail.page.kind === "FREE" && editable.freePages) return true;
  return detail.draft.blocks.some((block) => (editable.fields[block.type] ?? []).length > 0);
}

class ShopPageThumbnails extends HTMLElement {
  #frames = new Map(); // contentWindow -> { frame, payload }

  connectedCallback() {
    window.addEventListener("message", this.#onMessage);
    this.innerHTML = `
      <section class="shop-pages-overview" aria-labelledby="shop-pages-heading">
        <div class="shop-pages-overview__head">
          <h2 id="shop-pages-heading">Seiten Ihres Shops</h2>
          <p class="builder-hint">Die Vorschau zeigt Ihren Entwurf, nicht den öffentlichen Shop.</p>
        </div>
        <p class="builder-hint" id="thumbs-loading">Vorschau wird geladen …</p>
        <p class="builder-company-hint" id="thumbs-company-hint" hidden>${COMPANY_HINT}</p>
        <ul class="page-thumbs" id="page-thumbs"></ul>
        <a class="button-primary shop-pages-overview__edit" id="thumbs-edit" href="#/partner/shop/editor" hidden>
          <span>Shop bearbeiten</span><i data-lucide="arrow-right"></i>
        </a>
      </section>`;
    window.lucide?.createIcons();
    this.#load();
  }

  disconnectedCallback() {
    window.removeEventListener("message", this.#onMessage);
  }

  async #load() {
    const loading = this.querySelector("#thumbs-loading");
    try {
      const [list, theme, preview, editable] = await Promise.all([
        apiFetch("/partner/shop/pages"),
        apiFetch("/partner/shop/theme"),
        apiFetch("/partner/shop/preview"),
        apiFetch("/partner/shop/editable"),
      ]);
      this.dispatchEvent(new CustomEvent("shop-editable", { detail: { editable, list }, bubbles: true }));
      this.querySelector("#thumbs-edit").hidden = !editable.anyEditable;
      this.querySelector("#thumbs-company-hint").hidden = !editable.hasHidden;
      const [details, imageUrls] = await Promise.all([
        Promise.all(list.pages.map((page) => apiFetch(`/partner/shop/pages/${page.id}`))),
        articleImageUrls(preview.articles),
      ]);
      const assetUrls = {};
      const ids = [...new Set(details.flatMap((detail) => imageIds(detail.draft.blocks)))];
      await Promise.all(ids.map(async (id) => {
        assetUrls[id] = await assetObjectUrl(id).catch(() => "");
      }));
      // Without a builder every page is shown as a preview; with one only pages with something to change.
      const shown = editable.anyEditable ? details.filter((detail) => hasEditable(detail, editable)) : details;
      this.#render(shown, (detail) => previewPayload({
        preview,
        theme: theme.draft,
        pages: list.pages,
        page: detail.page,
        blocks: fillPlaceholders(detail.draft.blocks, editable.placeholders),
        assetUrls,
        imageUrls,
      }), editable.anyEditable);
      loading.hidden = true;
    } catch (error) {
      loading.textContent = `Vorschau konnte nicht geladen werden: ${error.message}`;
    }
  }

  // linked: a miniature opens the builder on its page; otherwise it is a preview only.
  #render(details, payloadFor, linked = true) {
    const grid = this.querySelector("#page-thumbs");
    grid.innerHTML = details
      .map(({ page }) => {
        const state = page.online ? "Online" : "Offline";
        const inner = `<span class="page-thumb__viewport">
              <iframe src="/shop.html?preview=1" title="Vorschau ${escapeHtml(page.menuName)}" tabindex="-1" aria-hidden="true" loading="lazy" data-page-id="${page.id}"></iframe>
            </span>
            <span class="page-thumb__caption">
              <span class="page-thumb__name">${escapeHtml(page.menuName)}</span>
              <span class="page-thumb__state${page.online ? " is-online" : ""}">${escapeHtml(state)}</span>
            </span>`;
        return `<li class="page-thumb">${linked
          ? `<a class="page-thumb__link" href="#/partner/shop/editor?page=${page.id}" aria-label="${escapeHtml(page.menuName)} bearbeiten">${inner}</a>`
          : `<div class="page-thumb__link page-thumb__link--static">${inner}</div>`}
        </li>`;
      })
      .join("");
    const byId = new Map(details.map((detail) => [detail.page.id, detail]));
    for (const frame of grid.querySelectorAll("iframe")) {
      this.#frames.set(frame.contentWindow, { frame, payload: payloadFor(byId.get(Number(frame.dataset.pageId))) });
    }
  }

  // Each frame announces itself once its renderer is ready.
  #onMessage = (event) => {
    if (event.origin !== location.origin || event.data?.type !== "papo-shop-preview-ready") return;
    const entry = this.#frames.get(event.source);
    if (entry) postPreview(entry.frame, entry.payload);
  };
}

customElements.define("shop-page-thumbnails", ShopPageThumbnails);
