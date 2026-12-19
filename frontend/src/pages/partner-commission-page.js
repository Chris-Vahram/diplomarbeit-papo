import { formatInstantDate } from "../lib/doi.js";
import { apiFetch } from "../lib/api.js";
import { formatNumber } from "../lib/format.js";
import { MOVEMENT_KIND_LABELS, PROVISIONAL_NOTICE, sumsHtml } from "../lib/commission.js";

// Partner page "Meine Provision" (commission-ledger "Movement views"): own provisional movements
// with period filter and sums; the acting user is never shown to the partner.
class PartnerCommissionPage extends HTMLElement {
  connectedCallback() {
    this.classList.add("area--partner");
    this.innerHTML = `
      <div class="list-header">
        <h1>Meine Provision</h1>
      </div>
      <p class="provisional-notice">${PROVISIONAL_NOTICE}</p>
      <form id="filter" class="entity-form entity-form--inline">
        <form-field label="Von" name="from" type="date"></form-field>
        <form-field label="Bis" name="to" type="date"></form-field>
        <div class="entity-form__actions"><button type="submit">Anzeigen</button></div>
      </form>
      <p class="ledger-sums" id="sums" aria-live="polite"></p>
      <data-table id="movement-table"></data-table>
    `;
    this.table = this.querySelector("#movement-table");
    this.table.columns = [
      { key: "date", label: "Datum", mobile: "meta" },
      { key: "order", label: "Bestellung", mobile: "title" },
      { key: "kind", label: "Art" },
      { key: "pp", label: "PP" },
      { key: "qp", label: "QP" },
      { key: "rate", label: "Satz" },
      { key: "amount", label: "Betrag (€)", mobile: "amount" },
      { key: "reason", label: "Grund" },
    ];
    this.table.emptyMessage = "Keine Bewegungen im gewählten Zeitraum.";
    this.table.retry = () => this.load();
    this.table.pageSize = 25;
    this.filter = this.querySelector("#filter");
    this.filter.addEventListener("submit", (event) => {
      event.preventDefault();
      this.load();
    });
    this.load();
  }

  async load() {
    const query = new URLSearchParams();
    for (const key of ["from", "to"]) {
      if (this.filter.elements[key].value) query.set(key, this.filter.elements[key].value);
    }
    try {
      const result = await apiFetch(`/partner/commission-movements?${query}`);
      this.querySelector("#sums").innerHTML = sumsHtml(result.sums);
      this.table.rows = result.movements.map((m) => ({
        date: formatInstantDate(m.createdAt),
        order: m.orderId ? `Nr. ${m.orderId}` : "–",
        kind: MOVEMENT_KIND_LABELS[m.kind] ?? m.kind,
        pp: formatNumber(m.pp),
        qp: formatNumber(m.qp),
        rate: m.ratePercent == null ? "–" : `${formatNumber(m.ratePercent)} %`,
        amount: formatNumber(m.amount),
        reason: m.reason ?? "–",
      }));
    } catch (error) {
      this.table.error = error.message;
    }
  }
}

customElements.define("partner-commission-page", PartnerCommissionPage);
