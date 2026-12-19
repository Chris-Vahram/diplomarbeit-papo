import { formatInstantDate } from "../lib/doi.js";
import { apiFetch, apiDownload } from "../lib/api.js";
import { escapeHtml } from "../lib/html.js";
import { formatEuro, formatNumber } from "../lib/format.js";
import { showToast } from "../components/toast-notice.js";
import { MOVEMENT_KIND_LABELS, sumsHtml } from "../lib/commission.js";


// Company page "Provision" (commission-ledger and bonus-pool specs): provisional movements of all
// own partners with filters and sums, manual corrections, and the company's bonus pool.
class CompanyCommissionPage extends HTMLElement {
  connectedCallback() {
    this.classList.add("area--company");
    this.innerHTML = `
      <div class="list-header">
        <h1>Provision</h1>
        <div class="list-header__actions">
          <a class="button-secondary" href="#/company/career">Karrierestufen</a>
          <button type="button" class="button-secondary" id="export-btn">Export (CSV)</button>
        </div>
      </div>
      <div class="segmented" role="group" aria-label="Ansicht">
        <button type="button" class="segmented__button" data-view="movements" aria-pressed="true">Bewegungen</button>
        <button type="button" class="segmented__button" data-view="pool" aria-pressed="false">Bonuspool</button>
      </div>

      <section data-panel="movements">
        <form id="movement-filter" class="entity-form entity-form--inline">
          <form-field label="Partner" name="partnerId"><select name="partnerId"><option value="">Alle Partner</option></select></form-field>
          <form-field label="Von" name="from" type="date"></form-field>
          <form-field label="Bis" name="to" type="date"></form-field>
          <form-field label="Art" name="kind">
            <select name="kind">
              <option value="">Alle</option>
              <option value="SALE">Verkauf</option>
              <option value="CORRECTION">Korrektur</option>
            </select>
          </form-field>
          <div class="entity-form__actions">
            <button type="submit">Anzeigen</button>
            <button type="button" class="button-primary" id="new-correction-btn">Korrektur buchen</button>
          </div>
        </form>
        <p class="ledger-sums" id="movement-sums" aria-live="polite"></p>
        <data-table id="movement-table"></data-table>
      </section>

      <section data-panel="pool" hidden>
        <p class="ledger-sums" id="pool-sums" aria-live="polite"></p>
        <form id="pool-filter" class="entity-form entity-form--inline">
          <form-field label="Art" name="kind">
            <select name="kind">
              <option value="">Alle</option>
              <option value="POOL_IN">Zuflüsse</option>
              <option value="POOL_USE">Verwendungen</option>
              <option value="CORRECTION">Korrekturen</option>
            </select>
          </form-field>
          <div class="entity-form__actions">
            <button type="submit">Anzeigen</button>
            <button type="button" class="button-primary" id="new-pool-btn">Poolbuchung</button>
          </div>
        </form>
        <data-table id="pool-table"></data-table>
      </section>

      <modal-dialog id="correction-modal" title="Korrektur buchen">
        <form id="correction-form" class="entity-form">
          <p class="form-hint">Korrekturen ändern keine bestehende Buchung, sondern werden zusätzlich gebucht.
            Negative Werte mit Minus eingeben.</p>
          <form-field label="Partner" name="partnerId"><select name="partnerId" required></select></form-field>
          <form-field label="PP" name="pp" type="number" step="0.01"></form-field>
          <form-field label="QP" name="qp" type="number" step="0.01"></form-field>
          <form-field label="Betrag (€)" name="amount" type="number" step="0.01"></form-field>
          <form-field label="Bezieht sich auf Buchung Nr. (optional)" name="reversesId" type="number" min="1" step="1"></form-field>
          <form-field class="form-field--wide" label="Grund" name="reason" required>
            <textarea name="reason" minlength="3" maxlength="500" rows="2"></textarea>
          </form-field>
          <div class="entity-form__actions"><button type="submit">Buchen</button></div>
        </form>
      </modal-dialog>

      <modal-dialog id="pool-modal" title="Poolbuchung">
        <form id="pool-form" class="entity-form">
          <form-field label="Art" name="kind">
            <select name="kind">
              <option value="POOL_IN">Zufluss</option>
              <option value="POOL_USE">Verwendung</option>
              <option value="CORRECTION">Korrektur (mit Vorzeichen)</option>
            </select>
          </form-field>
          <form-field label="Betrag (€)" name="amount" type="number" step="0.01" required></form-field>
          <form-field class="form-field--wide" label="Grund" name="reason" required>
            <textarea name="reason" minlength="3" maxlength="500" rows="2"></textarea>
          </form-field>
          <div class="entity-form__actions"><button type="submit">Buchen</button></div>
        </form>
      </modal-dialog>
    `;
    this.querySelectorAll("[data-view]").forEach((button) =>
      button.addEventListener("click", () => this.showView(button.dataset.view)));
    this.querySelector("#export-btn").addEventListener("click", () =>
      apiDownload("/company/commissions/export", "provisionen.csv").catch((error) => showToast(error.message, "error")));
    this.setUpMovements();
    this.setUpPool();
    this.loadPartners();
    this.loadMovements();
  }

  showView(view) {
    this.querySelectorAll("[data-view]").forEach((button) =>
      button.setAttribute("aria-pressed", String(button.dataset.view === view)));
    this.querySelectorAll("[data-panel]").forEach((panel) => { panel.hidden = panel.dataset.panel !== view; });
    if (view === "pool") this.loadPool();
  }

  setUpMovements() {
    this.movementTable = this.querySelector("#movement-table");
    this.movementTable.columns = [
      { key: "id", label: "Nr.", mobile: "meta" },
      { key: "date", label: "Datum", mobile: "meta" },
      { key: "partner", label: "Partner", mobile: "title" },
      { key: "order", label: "Bestellung" },
      { key: "kind", label: "Art" },
      { key: "pp", label: "PP" },
      { key: "qp", label: "QP" },
      { key: "rate", label: "Satz" },
      { key: "amount", label: "Betrag (€)", mobile: "amount" },
      { key: "status", label: "Status", mobile: "status" },
      { key: "reason", label: "Grund" },
      { key: "user", label: "Benutzer" },
      { key: "actions", label: "", html: true },
    ];
    this.movementTable.emptyMessage = "Keine Bewegungen im gewählten Zeitraum.";
    this.movementTable.retry = () => this.loadMovements();
    this.movementTable.pageSize = 25;
    this.movementFilter = this.querySelector("#movement-filter");
    this.movementFilter.addEventListener("submit", (event) => {
      event.preventDefault();
      this.loadMovements();
    });
    this.correctionModal = this.querySelector("#correction-modal");
    this.correctionForm = this.querySelector("#correction-form");
    this.querySelector("#new-correction-btn").addEventListener("click", () => this.openCorrection());
    this.movementTable.addEventListener("click", (event) => {
      const button = event.target.closest("[data-correct]");
      if (!button) return;
      const movement = this.movements.find((item) => String(item.id) === button.dataset.correct);
      if (movement) this.openCorrection(movement);
    });
    this.correctionForm.addEventListener("submit", (event) => this.bookCorrection(event));
  }

  setUpPool() {
    this.poolTable = this.querySelector("#pool-table");
    this.poolTable.columns = [
      { key: "id", label: "Nr.", mobile: "meta" },
      { key: "date", label: "Datum", mobile: "meta" },
      { key: "kind", label: "Art", mobile: "title" },
      { key: "amount", label: "Betrag (€)", mobile: "amount" },
      { key: "reason", label: "Grund" },
      { key: "user", label: "Benutzer" },
      { key: "reference", label: "Bezug" },
    ];
    this.poolTable.emptyMessage = "Noch keine Poolbuchungen.";
    this.poolTable.retry = () => this.loadPool();
    this.poolFilter = this.querySelector("#pool-filter");
    this.poolFilter.addEventListener("submit", (event) => {
      event.preventDefault();
      this.loadPool();
    });
    this.poolModal = this.querySelector("#pool-modal");
    this.poolForm = this.querySelector("#pool-form");
    this.querySelector("#new-pool-btn").addEventListener("click", () => {
      this.poolForm.reset();
      this.poolModal.open();
    });
    this.poolForm.addEventListener("submit", (event) => this.bookPool(event));
  }

  async loadPartners() {
    try {
      this.partners = await apiFetch("/company/partners");
    } catch {
      this.partners = [];
    }
    const options = this.partners.map((partner) =>
      `<option value="${partner.id}">${escapeHtml(partner.name)} (${escapeHtml(partner.partnerNumber)})</option>`).join("");
    this.movementFilter.elements.partnerId.innerHTML = `<option value="">Alle Partner</option>${options}`;
    this.correctionForm.elements.partnerId.innerHTML = options;
  }

  async loadMovements() {
    const el = this.movementFilter.elements;
    const query = new URLSearchParams();
    for (const key of ["partnerId", "from", "to", "kind"]) {
      if (el[key].value) query.set(key, el[key].value);
    }
    try {
      const result = await apiFetch(`/company/commission-movements?${query}`);
      this.movements = result.movements;
      this.querySelector("#movement-sums").innerHTML = sumsHtml(result.sums);
      this.movementTable.rows = this.movements.map((m) => ({
        id: m.id,
        date: formatInstantDate(m.createdAt),
        partner: m.partnerName ?? "–",
        order: m.orderId ? `Nr. ${m.orderId}` : "–",
        kind: MOVEMENT_KIND_LABELS[m.kind] ?? m.kind,
        pp: formatNumber(m.pp),
        qp: formatNumber(m.qp),
        rate: m.ratePercent == null ? "–" : `${formatNumber(m.ratePercent)} %`,
        amount: formatNumber(m.amount),
        status: m.status === "VORLAEUFIG" ? "vorläufig" : "abgerechnet",
        reason: m.reason ?? "–",
        user: m.createdBy,
        actions: `<button type="button" class="row-actions__secondary" data-correct="${m.id}">Korrigieren</button>`,
      }));
    } catch (error) {
      this.movements = [];
      this.movementTable.error = error.message;
    }
  }

  openCorrection(movement) {
    this.correctionForm.reset();
    if (movement) {
      this.correctionForm.elements.partnerId.value = String(movement.partnerId);
      this.correctionForm.elements.reversesId.value = movement.id;
    }
    this.correctionModal.open();
  }

  async bookCorrection(event) {
    event.preventDefault();
    const el = this.correctionForm.elements;
    const number = (field) => (el[field].value === "" ? null : Number(el[field].value));
    await this.submit(this.correctionForm, () => apiFetch("/company/commission-movements/corrections", {
      method: "POST",
      body: JSON.stringify({
        partnerId: Number(el.partnerId.value),
        pp: number("pp"),
        qp: number("qp"),
        amount: number("amount"),
        reason: el.reason.value,
        reversesId: number("reversesId"),
      }),
    }), "Korrektur gebucht.", this.correctionModal, () => this.loadMovements());
  }

  async loadPool() {
    const kind = this.poolFilter.elements.kind.value;
    try {
      const pool = await apiFetch(`/company/bonus-pool${kind ? `?kind=${kind}` : ""}`);
      this.querySelector("#pool-sums").innerHTML = `
        <span><strong>Stand: ${formatEuro(pool.balance)}</strong></span>
        <span>Zuflüsse: ${formatEuro(pool.inflows)}</span>
        <span>Verwendungen: ${formatEuro(pool.uses)}</span>
        <span>Korrekturen: ${formatEuro(pool.corrections)}</span>`;
      this.poolTable.rows = pool.movements.map((m) => ({
        id: m.id,
        date: formatInstantDate(m.createdAt),
        kind: m.kind === "CORRECTION" ? "Korrektur" : MOVEMENT_KIND_LABELS[m.kind] ?? m.kind,
        amount: formatNumber(m.amount),
        reason: m.reason ?? "–",
        user: m.createdBy,
        reference: m.reversesId ? `Nr. ${m.reversesId}` : "–",
      }));
    } catch (error) {
      this.poolTable.error = error.message;
    }
  }

  async bookPool(event) {
    event.preventDefault();
    const el = this.poolForm.elements;
    await this.submit(this.poolForm, () => apiFetch("/company/bonus-pool", {
      method: "POST",
      body: JSON.stringify({ kind: el.kind.value, amount: Number(el.amount.value), reason: el.reason.value }),
    }), "Poolbuchung gespeichert.", this.poolModal, () => this.loadPool());
  }

  async submit(form, request, success, modal, reload) {
    const button = form.querySelector("button[type='submit']");
    button.disabled = true;
    try {
      await request();
      showToast(success, "success");
      modal.close();
      await reload();
    } catch (error) {
      showToast(error.message, "error");
    } finally {
      button.disabled = false;
    }
  }
}

customElements.define("company-commission-page", CompanyCommissionPage);
