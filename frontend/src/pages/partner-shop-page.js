import { apiFetch } from "../lib/api.js";
import { renderShopStatus } from "../lib/shop-status.js";
import { changeListHtml, submittedText } from "../lib/shop-review.js";
import { showToast } from "../components/toast-notice.js";
import "../shop-editor/page-thumbnails.js";

// "Mein Webshop" (partner-shop spec): status, public link and the company's offline
// reason (identifier and release are company decisions), the open submission or the last
// rejection (shop-change-review spec), then miniatures of the shop's pages and the entry into
// the full-screen builder (shop-builder spec). If the company's shop settings leave nothing
// for the partner to change, there is no builder: submitting or publishing happens here.
class PartnerShopPage extends HTMLElement {
  #shop = null;
  // { editable, list } from the miniatures (GET /partner/shop/editable, /partner/shop/pages).
  #rights = null;

  connectedCallback() {
    this.classList.add("area--partner");
    this.innerHTML = `
      <h1>Mein Webshop</h1>
      <p class="page-intro">Hier gestalten Sie Ihren öffentlichen Shop und sehen seinen Status. Kennung und Freigabe legt das Unternehmen fest: Ihr Shop und seine Änderungen gehen online, sobald das Unternehmen Ihre Einreichung freigibt.</p>
      <section class="shop-panel" aria-labelledby="shop-status-heading">
        <div class="shop-panel__head">
          <h2 id="shop-status-heading">Status</h2>
          <span id="shop-badge" aria-live="polite"></span>
        </div>
        <p id="shop-loading">Status wird geladen …</p>
        <p id="shop-hint" class="shop-panel__hint" hidden></p>
        <p id="shop-env-notice" class="shop-panel__env" hidden>Öffentliche Shops sind auf dieser Umgebung noch deaktiviert.</p>
        <div id="shop-reason" class="shop-panel__reason" hidden>
          <strong>Grund:</strong> <span id="shop-reason-text"></span>
        </div>
        <dl id="shop-details" class="profile-readonly shop-panel__details" hidden>
          <dt>Kennung</dt><dd id="shop-kennung"></dd>
          <dt>Öffentlicher Link</dt><dd id="shop-link"></dd>
          <dt>Bearbeitungsstand</dt><dd id="shop-draft-state"></dd>
          <dt>Prüfung</dt><dd id="shop-review-state"></dd>
        </dl>
        <div id="shop-rejection" class="shop-panel__reason" hidden>
          <strong>Abgelehnt.</strong> Grund: <span id="shop-rejection-reason"></span>
          <details><summary>Abgelehnte Änderungen</summary><div id="shop-rejection-changes"></div></details>
        </div>
        <div class="shop-panel__actions" id="shop-review-actions" hidden>
          <a class="button-primary" id="shop-submit-link" href="#/partner/shop/editor" hidden>Zur Prüfung einreichen</a>
          <button type="button" class="button-primary" id="shop-submit" hidden>Zur Prüfung einreichen</button>
          <button type="button" class="button-secondary" id="shop-withdraw" hidden>Einreichung zurückziehen</button>
        </div>
        <div id="shop-withdraw-confirm" class="shop-panel__confirm" role="group" aria-labelledby="shop-withdraw-question" hidden>
          <p id="shop-withdraw-question"><strong>Einreichung wirklich zurückziehen?</strong> Ihr Entwurf und der öffentliche Shop bleiben, wie sie sind.</p>
          <div class="shop-panel__actions">
            <button type="button" class="button-primary" id="shop-withdraw-confirm-btn">Zurückziehen</button>
            <button type="button" class="button-secondary" id="shop-withdraw-cancel">Abbrechen</button>
          </div>
        </div>
        <p id="shop-error" class="trade-proof-card__error" role="alert" hidden></p>
        <button type="button" class="button-secondary" id="shop-retry" hidden>Erneut laden</button>
      </section>
      <shop-page-thumbnails></shop-page-thumbnails>
    `;
    this.querySelector("#shop-retry").addEventListener("click", () => this.load());
    this.querySelector("#shop-withdraw").addEventListener("click", () => {
      this.querySelector("#shop-withdraw-confirm").hidden = false;
      this.querySelector("#shop-withdraw-confirm-btn").focus();
    });
    this.querySelector("#shop-withdraw-cancel").addEventListener("click", () => {
      this.querySelector("#shop-withdraw-confirm").hidden = true;
    });
    this.querySelector("#shop-withdraw-confirm-btn").addEventListener("click", () => this.withdraw());
    this.querySelector("#shop-submit").addEventListener("click", () => this.submit());
    this.addEventListener("shop-editable", (event) => {
      this.#rights = event.detail;
      if (this.#shop) this.renderReview(this.#shop);
    });
    this.load();
  }

  async load() {
    const loading = this.querySelector("#shop-loading");
    const error = this.querySelector("#shop-error");
    const retry = this.querySelector("#shop-retry");
    loading.hidden = false;
    loading.textContent = "Status wird geladen …";
    error.hidden = true;
    retry.hidden = true;
    try {
      this.render(await apiFetch("/partner/shop"));
      loading.hidden = true;
    } catch (loadError) {
      loading.textContent = "Status konnte nicht geladen werden.";
      error.textContent = loadError.message;
      error.hidden = false;
      retry.hidden = false;
    }
  }

  render(shop) {
    this.#shop = shop;
    this.querySelector("#shop-kennung").textContent = shop.kennung;
    // shop-publication "Change indicator": draft compared with the live shop.
    this.querySelector("#shop-draft-state").textContent = shop.draftChanged
      ? "Unveröffentlichte Änderungen – im Editor veröffentlichen oder zur Prüfung einreichen"
      : "Alles veröffentlicht";
    renderShopStatus(this, shop);
    this.renderReview(shop);
  }

  // Open submission with its time, or the last rejection until the next submission.
  renderReview(shop) {
    const submission = shop.submission;
    const rejection = !submission ? shop.lastRejection : null;
    this.querySelector("#shop-review-state").textContent = submission
      ? `${submission.fullReview ? "Shop" : "Änderung"} in Prüfung – ${submittedText(submission).replace("Eingereicht", "eingereicht")}`
      : rejection ? "Letzte Einreichung abgelehnt" : "Keine offene Einreichung";
    this.querySelector("#shop-rejection").hidden = !rejection;
    if (rejection) {
      this.querySelector("#shop-rejection-reason").textContent = rejection.reason;
      this.querySelector("#shop-rejection-changes").innerHTML = changeListHtml(rejection.changes);
    }
    // Going online needs a submission: first release, after a takedown or after a rejection.
    const needsSubmission = !submission && (shop.status === "NOT_RELEASED" || shop.status === "OFFLINE_COMPANY");
    // Without a builder the action is here: also for draft changes from before the settings.
    const noBuilder = this.#rights && !this.#rights.editable.anyEditable;
    const direct = noBuilder && !submission && (needsSubmission || shop.draftChanged);
    this.querySelector("#shop-submit-link").hidden = !needsSubmission || noBuilder;
    this.querySelector("#shop-submit").hidden = !direct;
    this.querySelector("#shop-withdraw").hidden = !submission;
    this.querySelector("#shop-review-actions").hidden = !needsSubmission && !submission && !direct;
    if (direct) this.#labelSubmit();
    this.querySelector("#shop-withdraw-confirm").hidden = true;
  }

  // "Zur Prüfung einreichen" or "Shop veröffentlichen", as the server decides (shop-change-review).
  async #labelSubmit() {
    try {
      const preview = await apiFetch("/partner/shop/publish-preview");
      this.querySelector("#shop-submit").textContent = preview.result === "publish" ? "Shop veröffentlichen" : "Zur Prüfung einreichen";
    } catch {
      // The label stays; submitting asks the server again.
    }
  }

  async submit() {
    const button = this.querySelector("#shop-submit");
    button.disabled = true;
    try {
      const list = await apiFetch("/partner/shop/pages");
      const answer = await apiFetch("/partner/shop/publish", {
        method: "POST",
        body: JSON.stringify({ draftRevision: list.draftRevision }),
      });
      showToast(answer.result === "submitted"
        ? "Ihr Shop wurde zur Prüfung eingereicht."
        : "Der Shop ist veröffentlicht.", "success");
      await this.load();
    } catch (error) {
      showToast(error.message, error.status === 409 ? "info" : "error");
    } finally {
      button.disabled = false;
    }
  }

  async withdraw() {
    const button = this.querySelector("#shop-withdraw-confirm-btn");
    button.disabled = true;
    try {
      this.render(await apiFetch("/partner/shop/submission/withdraw", { method: "POST" }));
      showToast("Die Einreichung wurde zurückgezogen.", "success");
    } catch (error) {
      showToast(error.message, "error");
    } finally {
      button.disabled = false;
    }
  }
}

customElements.define("partner-shop-page", PartnerShopPage);
