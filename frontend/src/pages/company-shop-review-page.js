import { apiFetch, apiFetchBlob } from "../lib/api.js";
import { escapeHtml } from "../lib/html.js";
import { showToast } from "../components/toast-notice.js";
import { stateHtml } from "../lib/states.js";
import { refreshShopReviewsBadge } from "../lib/router.js";
import { REVIEW_KIND, groupChanges, submittedText, workingDaysText } from "../lib/shop-review.js";
import { articleImageUrls, imageIds } from "../shop-editor/preview-payload.js";

const LEGAL_MISSING = "Bitte zuerst alle Rechtstexte im Firmenprofil hinterlegen.";

// Review view "Shop-Prüfung" (shop-change-review spec "Review view", "Approval and rejection"),
// full screen at #/company/shop-review?id=<review>: one preview in computer or phone width with
// the switch "Vorher | Nachher" (same page, same relative scroll position), the change list that
// opens the page and marks the changed section, and the decision. A full review shows only the
// submission with the list of all its pages.
class CompanyShopReviewPage extends HTMLElement {
  #review = null;
  #side = "after";
  #page = null;
  #device = "desktop";
  #markBlockId = null;
  #scrollRatio = null;
  #assetUrls = {};
  #imageUrls = {};
  #frameReady = false;

  connectedCallback() {
    this.classList.add("area--company");
    this.innerHTML = `<div class="review-view">${stateHtml("loading", "Einreichung wird geladen …")}</div>`;
    window.addEventListener("message", this.#onMessage);
    this.#load();
  }

  disconnectedCallback() {
    window.removeEventListener("message", this.#onMessage);
    Object.values(this.#assetUrls).forEach((url) => url && URL.revokeObjectURL(url));
  }

  get #id() {
    return new URLSearchParams(location.hash.split("?")[1] ?? "").get("id");
  }

  async #load() {
    try {
      this.#review = await apiFetch(`/company/shop-reviews/${encodeURIComponent(this.#id ?? "")}`);
    } catch (error) {
      this.querySelector(".review-view").innerHTML = `${stateHtml("error", error.message, {
        action: `<a class="button-primary" href="#/company/shop-reviews">Zu den Shop-Prüfungen</a>`,
      })}`;
      window.lucide?.createIcons();
      return;
    }
    const review = this.#review;
    this.#side = "after";
    this.#page = review.after.state.pages[0] ?? null;
    this.#renderLayout();
    await this.#loadImages();
    this.#renderPreview();
  }

  #renderLayout() {
    const review = this.#review;
    const full = review.fullReview;
    this.querySelector(".review-view").innerHTML = `
      <header class="review-view__bar">
        <a class="builder-back" href="#/company/shop-reviews"><i data-lucide="arrow-left"></i><span>Zurück</span></a>
        <div class="review-view__title">
          <h1>Shop-Prüfung: ${escapeHtml(review.partnerName)}</h1>
          <p>${REVIEW_KIND[full]} · ${escapeHtml(submittedText(review))} von ${escapeHtml(review.submittedBy)} · wartet ${escapeHtml(workingDaysText(review.workingDaysWaiting))}</p>
        </div>
        <div class="builder-device" role="group" aria-label="Stand" ${full ? "hidden" : ""}>
          <button type="button" data-side="before" aria-pressed="false">Vorher</button>
          <button type="button" data-side="after" aria-pressed="true">Nachher</button>
        </div>
        <div class="builder-device" role="group" aria-label="Vorschaugröße">
          <button type="button" data-device="desktop" aria-pressed="true">Computer</button>
          <button type="button" data-device="mobile" aria-pressed="false">Handy</button>
        </div>
        <div class="review-view__actions">
          <button type="button" class="button-danger" id="review-reject">Ablehnen</button>
          <button type="button" class="button-primary" id="review-approve" ${review.legalBlocked ? "disabled" : ""}>Freigeben</button>
        </div>
      </header>
      ${review.settingsChanged ? `<p class="review-view__notice" role="status">Shop-Anpassungsberechtigungen haben sich geändert.</p>` : ""}
      ${review.legalBlocked ? `<p class="review-view__notice review-view__notice--error" role="alert">${LEGAL_MISSING} <a href="#/company/profile">Zum Firmenprofil</a></p>` : ""}
      <div class="review-view__body">
        <aside class="review-view__aside" aria-label="${full ? "Seiten" : "Änderungen"}">
          ${full ? this.#pagesHtml() : this.#changesHtml()}
        </aside>
        <div class="review-view__stage">
          <p class="review-view__page" id="review-page-label" aria-live="polite"></p>
          <iframe class="demo-viewer__frame review-view__frame" data-device="desktop"
            src="/shop.html?preview=1&review=1" title="Vorschau der Einreichung"></iframe>
        </div>
      </div>
      <modal-dialog title="Einreichung freigeben" id="approve-dialog">
        <p>${full
          ? "Der Shop geht mit diesem Stand online."
          : "Die Änderungen werden sofort im öffentlichen Shop sichtbar."}</p>
        <p id="approve-error" class="trade-proof-card__error" role="alert" hidden></p>
        <div class="entity-form__actions">
          <button type="button" class="button-secondary" data-close>Abbrechen</button>
          <button type="button" class="button-primary" id="approve-confirm">Freigeben</button>
        </div>
      </modal-dialog>
      <modal-dialog title="Einreichung ablehnen" id="reject-dialog">
        <form id="reject-form" class="entity-form" novalidate>
          <label class="form-field">
            <span class="form-field__label">Grund (für den Partner sichtbar) *</span>
            <textarea name="reason" rows="4" minlength="10" maxlength="500" required aria-describedby="reject-count"></textarea>
            <span class="form-field__error" id="reject-error" hidden></span>
          </label>
          <p class="partner-form__hint" id="reject-count">10 bis 500 Zeichen.</p>
          <div class="entity-form__actions">
            <button type="button" class="button-secondary" data-close>Abbrechen</button>
            <button type="submit" class="button-danger">Ablehnen</button>
          </div>
        </form>
      </modal-dialog>`;
    this.#bind();
    this.#renderToggles();
    window.lucide?.createIcons();
  }

  #changesHtml() {
    const entries = this.#review.changes;
    if (!entries.length) {
      return `<h2 class="review-view__aside-title">Änderungen</h2><p class="review-changes__empty">Keine Änderungen gegenüber dem öffentlichen Shop.</p>`;
    }
    let index = 0;
    const groups = groupChanges(entries).map((group) => `<section class="review-changes__group">
        <h3 class="review-changes__title">${escapeHtml(group.title)}</h3>
        <ul class="review-changes review-changes--jump">${group.entries.map((entry) => {
          const position = entries.indexOf(entry);
          index += 1;
          return `<li><button type="button" data-change="${position}">${escapeHtml(entry.label)}</button></li>`;
        }).join("")}</ul>
      </section>`).join("");
    return `<h2 class="review-view__aside-title">Änderungen (${index})</h2>
      <p class="review-view__aside-hint">Ein Klick öffnet die Seite und markiert den geänderten Abschnitt.</p>${groups}`;
  }

  #pagesHtml() {
    const pages = this.#review.after.state.pages;
    return `<h2 class="review-view__aside-title">Vollprüfung</h2>
      <p class="review-view__aside-hint">Der ganze Shop wird geprüft. Bitte jede Seite ansehen.</p>
      <ul class="review-changes review-changes--jump">${pages.map((page, index) => `<li>
        <button type="button" data-page-index="${index}">${escapeHtml(page.menuName)}${page.online ? "" : " (offline)"}</button>
      </li>`).join("")}</ul>`;
  }

  #bind() {
    this.querySelectorAll("[data-side]").forEach((button) => button.addEventListener("click", () => this.#switchSide(button.dataset.side)));
    this.querySelectorAll("[data-device]").forEach((button) => {
      if (button.tagName !== "BUTTON") return;
      button.addEventListener("click", () => {
        this.#device = button.dataset.device;
        this.#keepPosition();
        this.#renderToggles();
        this.#renderPreview();
      });
    });
    this.querySelector(".review-view__aside").addEventListener("click", (event) => {
      const change = event.target.closest("[data-change]");
      const page = event.target.closest("[data-page-index]");
      if (change) this.#jumpTo(this.#review.changes[Number(change.dataset.change)]);
      if (page) {
        this.#page = this.#review.after.state.pages[Number(page.dataset.pageIndex)];
        this.#markBlockId = null;
        this.#scrollRatio = 0;
        this.#renderPreview();
      }
    });
    this.querySelectorAll("[data-close]").forEach((button) => button.addEventListener("click", () => button.closest("modal-dialog").close()));
    this.querySelector("#review-approve").addEventListener("click", () => {
      this.querySelector("#approve-error").hidden = true;
      this.querySelector("#approve-dialog").open();
    });
    this.querySelector("#approve-confirm").addEventListener("click", () => this.#approve());
    this.querySelector("#review-reject").addEventListener("click", () => {
      this.querySelector("#reject-form").reset();
      this.querySelector("#reject-error").hidden = true;
      this.querySelector("#reject-dialog").open();
    });
    const form = this.querySelector("#reject-form");
    form.elements.reason.addEventListener("input", () => {
      const length = form.elements.reason.value.trim().length;
      this.querySelector("#reject-count").textContent = `${length} von 500 Zeichen (mindestens 10).`;
    });
    form.addEventListener("submit", (event) => this.#reject(event));
  }

  #renderToggles() {
    this.querySelectorAll("button[data-side]").forEach((button) =>
      button.setAttribute("aria-pressed", String(button.dataset.side === this.#side)));
    this.querySelectorAll("button[data-device]").forEach((button) =>
      button.setAttribute("aria-pressed", String(button.dataset.device === this.#device)));
    this.querySelector(".review-view__frame").dataset.device = this.#device;
  }

  // Relative scroll position of the preview, kept across the switches.
  #keepPosition() {
    const frame = this.querySelector(".review-view__frame");
    try {
      const view = frame.contentWindow;
      const max = view.document.documentElement.scrollHeight - view.innerHeight;
      this.#scrollRatio = max > 0 ? view.scrollY / max : 0;
    } catch {
      this.#scrollRatio = 0;
    }
    this.#markBlockId = null;
  }

  #switchSide(side) {
    if (side === this.#side || (side === "before" && !this.#review.before)) return;
    this.#keepPosition();
    const target = this.#sideData(side).state.pages;
    const match = matchPage(target, this.#page);
    if (!match) {
      showToast(side === "before"
        ? `Die Seite „${this.#page.menuName}“ gibt es im öffentlichen Shop noch nicht.`
        : `Die Seite „${this.#page.menuName}“ wurde in der Einreichung gelöscht.`, "info");
      this.#scrollRatio = 0;
    }
    this.#side = side;
    this.#page = match ?? target[0];
    this.#renderToggles();
    this.#renderPreview();
  }

  // Removed sections and pages exist only in "Vorher"; everything else is shown in "Nachher".
  #jumpTo(entry) {
    const removed = entry.kind === "REMOVED";
    const side = removed && this.#review.before ? "before" : "after";
    const pages = this.#sideData(side).state.pages;
    let page = null;
    if (entry.area !== "THEME") {
      page = matchPage(pages, { pageId: entry.pageId, segment: side === "before" ? entry.baseSegment ?? entry.segment : entry.segment });
    }
    this.#side = side;
    this.#page = page ?? pages[0];
    this.#markBlockId = entry.blockId ?? null;
    this.#scrollRatio = 0;
    this.#renderToggles();
    this.#renderPreview();
  }

  #sideData(side) {
    return side === "before" ? this.#review.before : this.#review.after;
  }

  // Shop images come through the company's review endpoint (not public yet), article images
  // through the portal; both as object URLs for the preview.
  async #loadImages() {
    const review = this.#review;
    const blocks = [review.after, review.before].filter(Boolean)
      .flatMap((side) => side.state.pages.flatMap((page) => page.blocks ?? []));
    const ids = imageIds(blocks).filter((id) => Number.isInteger(Number(id)));
    await Promise.all(ids.map(async (id) => {
      try {
        const blob = await apiFetchBlob(`/company/shop-reviews/${encodeURIComponent(review.id)}/assets/${encodeURIComponent(id)}`);
        this.#assetUrls[id] = URL.createObjectURL(blob);
      } catch {
        this.#assetUrls[id] = "";
      }
    }));
    this.#imageUrls = await articleImageUrls(review.articles);
  }

  #payload() {
    const review = this.#review;
    const side = this.#sideData(this.#side);
    const page = this.#page;
    const detail = page?.slot === "ARTICLE_DETAIL";
    return {
      shop: review.shop,
      theme: side.state.theme,
      navigation: side.navigation,
      page: {
        menuName: page?.menuName ?? "",
        path: page?.slot === "HOME" ? "" : detail ? "artikel" : page?.segment ?? "",
        blocks: page?.blocks ?? [],
      },
      article: detail ? review.articles[0] ?? null : null,
      articles: review.articles,
      assetUrls: this.#assetUrls,
      imageUrls: this.#imageUrls,
      selectedBlockId: null,
      markers: {},
      markBlockId: this.#markBlockId,
      scrollRatio: this.#scrollRatio,
    };
  }

  #renderPreview() {
    if (!this.#review) return;
    const label = this.querySelector("#review-page-label");
    const sideName = this.#review.fullReview ? "Einreichung" : this.#side === "before" ? "Vorher (öffentlicher Shop)" : "Nachher (Einreichung)";
    label.textContent = `${sideName} · Seite „${this.#page?.menuName ?? ""}“${this.#page && !this.#page.online ? " (offline)" : ""}`;
    if (!this.#frameReady) return;
    const frame = this.querySelector(".review-view__frame");
    frame.contentWindow?.postMessage({ type: "papo-shop-preview", payload: this.#payload() }, location.origin);
  }

  #onMessage = (event) => {
    const frame = this.querySelector(".review-view__frame");
    if (!frame || event.source !== frame.contentWindow || event.origin !== location.origin) return;
    if (event.data?.type === "papo-shop-preview-ready") {
      this.#frameReady = true;
      this.#renderPreview();
    }
  };

  async #approve() {
    const button = this.querySelector("#approve-confirm");
    button.disabled = true;
    try {
      await apiFetch(`/company/shop-reviews/${encodeURIComponent(this.#review.id)}/approve`, {
        method: "POST",
        body: JSON.stringify({ snapshotId: this.#review.snapshotId }),
      });
      this.querySelector("#approve-dialog").close();
      showToast(this.#review.fullReview
        ? `Shop von ${this.#review.partnerName} freigegeben. Er ist jetzt online.`
        : `Änderungen von ${this.#review.partnerName} freigegeben.`, "success");
      this.#done();
    } catch (error) {
      const message = this.querySelector("#approve-error");
      message.textContent = error.message;
      message.hidden = false;
      button.disabled = false;
    }
  }

  async #reject(event) {
    event.preventDefault();
    const form = this.querySelector("#reject-form");
    const reason = form.elements.reason.value.trim();
    const error = this.querySelector("#reject-error");
    if (reason.length < 10 || reason.length > 500) {
      error.textContent = "Bitte einen Grund mit 10 bis 500 Zeichen angeben.";
      error.hidden = false;
      form.elements.reason.focus();
      return;
    }
    const button = form.querySelector("button[type=submit]");
    button.disabled = true;
    try {
      await apiFetch(`/company/shop-reviews/${encodeURIComponent(this.#review.id)}/reject`, {
        method: "POST",
        body: JSON.stringify({ snapshotId: this.#review.snapshotId, reason }),
      });
      this.querySelector("#reject-dialog").close();
      showToast(`Einreichung von ${this.#review.partnerName} abgelehnt. Der Partner sieht den Grund.`, "success");
      this.#done();
    } catch (requestError) {
      error.textContent = requestError.message;
      error.hidden = false;
      button.disabled = false;
    }
  }

  #done() {
    refreshShopReviewsBadge();
    location.hash = "#/company/shop-reviews";
  }
}

// Same page in the other state: by id, then fixed slot, then address.
function matchPage(pages, page) {
  if (!page) return null;
  return pages.find((candidate) => page.pageId != null && candidate.pageId === page.pageId)
    ?? pages.find((candidate) => page.slot && candidate.slot === page.slot)
    ?? pages.find((candidate) => candidate.segment === page.segment)
    ?? null;
}

customElements.define("company-shop-review-page", CompanyShopReviewPage);
