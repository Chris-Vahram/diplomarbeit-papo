import { apiFetch } from "../lib/api.js";
import { escapeHtml } from "../lib/html.js";
import { formatDateTime } from "../lib/format.js";
import { REVIEW_KIND, workingDaysText } from "../lib/shop-review.js";

// "Shop-Prüfungen" (shop-change-review spec "Review queue and counters"): open submissions of
// the company's partners, oldest first; a row opens the full-screen review view.
class CompanyShopReviewListPage extends HTMLElement {
  connectedCallback() {
    this.classList.add("area--company");
    this.innerHTML = `
      <div class="list-header">
        <h1>Shop-Prüfungen</h1>
        <div class="list-header__actions">
          <a class="button-secondary" href="#/company/shop-settings">Erinnerungen einstellen</a>
        </div>
      </div>
      <p class="page-intro">Partner reichen ihren Webshop zur Prüfung ein. Er geht erst online, wenn Sie die Einreichung freigeben. Solange eine Prüfung offen ist, kann der Partner nichts veröffentlichen.</p>
      <data-table id="review-table"></data-table>
    `;
    this.table = this.querySelector("#review-table");
    this.table.columns = [
      { key: "partnerName", label: "Partner", mobile: "title" },
      { key: "kind", label: "Art", mobile: "meta" },
      { key: "submitted", label: "Erstmals eingereicht", mobile: "meta" },
      { key: "waiting", label: "Wartet", mobile: "status" },
      { key: "actions", label: "", html: true },
    ];
    this.table.emptyMessage = "Keine offenen Shop-Prüfungen.";
    this.table.emptyHint = "Sobald ein Partner seinen Webshop einreicht, erscheint er hier.";
    this.table.retry = () => this.load();
    this.load();
  }

  async load() {
    try {
      const reviews = await apiFetch("/company/shop-reviews");
      this.table.rows = reviews.map((review) => ({
        partnerName: review.partnerName,
        kind: REVIEW_KIND[review.fullReview],
        submitted: formatDateTime(review.firstSubmittedAt),
        waiting: workingDaysText(review.workingDaysWaiting),
        actions: `<div class="row-actions">
          <a class="button-primary" href="#/company/shop-review?id=${encodeURIComponent(review.id)}"
            aria-label="Einreichung von ${escapeHtml(review.partnerName)} prüfen">Prüfen</a>
        </div>`,
      }));
    } catch (error) {
      this.table.error = error.message;
    }
  }
}

customElements.define("company-shop-review-list-page", CompanyShopReviewListPage);
