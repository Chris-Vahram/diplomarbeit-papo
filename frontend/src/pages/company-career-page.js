import { apiFetch } from "../lib/api.js";
import { escapeHtml } from "../lib/html.js";
import { formatNumber } from "../lib/format.js";
import { showToast } from "../components/toast-notice.js";

// Company page "Karrierestufen" (career-levels and commission-models specs): levels with QP
// thresholds, the commission model catalog and the rate matrix level x model.
class CompanyCareerPage extends HTMLElement {
  connectedCallback() {
    this.classList.add("area--company");
    this.innerHTML = `
      <div class="list-header">
        <h1>Karrierestufen</h1>
        <div class="list-header__actions">
          <a class="button-secondary" href="#/company/commission">Zur Provision</a>
          <button type="button" class="button-primary" id="new-level-btn">Neue Stufe</button>
        </div>
      </div>
      <p class="page-hint">Die niedrigste Stufe beginnt bei 0 QP. Partner steigen automatisch auf, sobald ihre
        QP aus abgeschlossenen Bestellungen und Korrekturen die Grenze einer höheren Stufe erreichen.
        Geänderte Stufen und Sätze gelten nur für Buchungen ab jetzt.</p>
      <data-table id="level-table"></data-table>
      <modal-dialog id="level-modal" title="Neue Stufe">
        <form id="level-form" class="entity-form">
          <input type="hidden" name="id" />
          <form-field label="Rang (1 = niedrigste Stufe)" name="rank" type="number" min="1" max="999" step="1" required></form-field>
          <form-field label="Name" name="name" required></form-field>
          <form-field label="QP-Grenze" name="qpThreshold" type="number" min="0" step="0.01" required></form-field>
          <div class="entity-form__actions"><button type="submit">Speichern</button></div>
        </form>
      </modal-dialog>

      <div class="list-header list-header--section">
        <h2>Provisionsmodelle</h2>
        <div class="list-header__actions">
          <button type="button" class="button-primary" id="new-model-btn">Neues Provisionsmodell</button>
        </div>
      </div>
      <data-table id="model-table"></data-table>
      <modal-dialog id="model-modal" title="Neues Provisionsmodell">
        <form id="model-form" class="entity-form">
          <input type="hidden" name="id" />
          <form-field label="Kürzel (z. B. VITALSTOFF)" name="code" required></form-field>
          <form-field label="Name" name="name" required></form-field>
          <form-field label="Eigenrabatt ab kumulierten PP (leer = sofort)" name="ownDiscountThresholdPp" type="number" min="0" step="0.01"></form-field>
          <label class="checkbox-field"><input type="checkbox" name="active" checked /> Aktiv</label>
          <div class="entity-form__actions"><button type="submit">Speichern</button></div>
        </form>
      </modal-dialog>

      <div class="list-header list-header--section">
        <h2>Provisionssätze</h2>
      </div>
      <p class="page-hint" id="rate-hint"></p>
      <data-table id="rate-matrix"></data-table>
      <modal-dialog id="rate-modal" title="Sätze bearbeiten">
        <form id="rate-form" class="entity-form">
          <input type="hidden" name="levelId" />
          <input type="hidden" name="modelId" />
          <p class="form-hint" id="rate-context"></p>
          <form-field label="Verkaufsanteil in %" name="salesPercent" type="number" min="0" max="100" step="0.01" required></form-field>
          <form-field label="Einschulungsbonus in % (nur gespeichert)" name="trainingBonusPercent" type="number" min="0" max="100" step="0.01" required></form-field>
          <form-field label="Eigenrabatt in % (leer = wie Verkauf)" name="ownDiscountPercent" type="number" min="0" max="100" step="0.01"></form-field>
          <p class="form-hint">Rabatt des Partners auf eigene Bestellungen. Ohne Eintrag folgt er dem Verkaufsanteil.</p>
          <div class="entity-form__actions">
            <button type="button" class="button-secondary" id="rate-own-reset">Eigenrabatt zurücksetzen</button>
            <button type="submit">Speichern</button>
          </div>
        </form>
      </modal-dialog>
    `;
    this.setUpLevels();
    this.setUpModels();
    this.setUpRates();
    this.load();
  }

  setUpLevels() {
    this.levelTable = this.querySelector("#level-table");
    this.levelTable.columns = [
      { key: "rank", label: "Rang", mobile: "meta" },
      { key: "name", label: "Name", mobile: "title" },
      { key: "threshold", label: "QP-Grenze" },
      { key: "partners", label: "Partner" },
      { key: "actions", label: "", html: true },
    ];
    this.levelTable.emptyMessage = "Noch keine Stufen angelegt.";
    this.levelTable.retry = () => this.load();
    this.levelModal = this.querySelector("#level-modal");
    this.levelForm = this.querySelector("#level-form");
    this.querySelector("#new-level-btn").addEventListener("click", () => {
      this.levelForm.reset();
      this.levelForm.elements.id.value = "";
      this.levelForm.elements.rank.disabled = false;
      const highest = this.levels.at(-1);
      this.levelForm.elements.rank.value = highest ? highest.rank + 1 : 1;
      this.levelModal.setAttribute("title", "Neue Stufe");
      this.levelModal.open();
    });
    this.levelTable.addEventListener("click", (event) => {
      const edit = event.target.closest("[data-edit-level]");
      const remove = event.target.closest("[data-delete-level]");
      if (edit) this.editLevel(edit.dataset.editLevel);
      if (remove) this.deleteLevel(remove.dataset.deleteLevel);
    });
    this.levelForm.addEventListener("submit", (event) => this.saveLevel(event));
  }

  setUpModels() {
    this.modelTable = this.querySelector("#model-table");
    this.modelTable.columns = [
      { key: "code", label: "Kürzel", mobile: "meta" },
      { key: "name", label: "Name", mobile: "title" },
      { key: "threshold", label: "Eigenrabatt ab" },
      { key: "activeLabel", label: "Status", mobile: "status" },
      { key: "actions", label: "", html: true },
    ];
    this.modelTable.emptyMessage = "Noch keine Provisionsmodelle angelegt. Artikel ohne Modell bringen keine Provision.";
    this.modelTable.retry = () => this.load();
    this.modelModal = this.querySelector("#model-modal");
    this.modelForm = this.querySelector("#model-form");
    this.querySelector("#new-model-btn").addEventListener("click", () => {
      this.modelForm.reset();
      this.modelForm.elements.id.value = "";
      this.modelForm.elements.active.checked = true;
      this.modelModal.setAttribute("title", "Neues Provisionsmodell");
      this.modelModal.open();
    });
    this.modelTable.addEventListener("click", (event) => {
      const button = event.target.closest("[data-edit-model]");
      const model = button && this.models.find((item) => String(item.id) === button.dataset.editModel);
      if (!model) return;
      const el = this.modelForm.elements;
      el.id.value = model.id;
      el.code.value = model.code;
      el.name.value = model.name;
      el.ownDiscountThresholdPp.value = model.ownDiscountThresholdPp ?? "";
      el.active.checked = model.active;
      this.modelModal.setAttribute("title", "Provisionsmodell bearbeiten");
      this.modelModal.open();
    });
    this.modelForm.addEventListener("submit", (event) => this.saveModel(event));
  }

  setUpRates() {
    this.rateModal = this.querySelector("#rate-modal");
    this.rateForm = this.querySelector("#rate-form");
    this.querySelector("#rate-matrix").addEventListener("click", (event) => {
      const button = event.target.closest("[data-rate]");
      if (!button) return;
      const [levelId, modelId] = button.dataset.rate.split(":");
      const level = this.levels.find((item) => String(item.id) === levelId);
      const model = this.models.find((item) => String(item.id) === modelId);
      const rate = this.rateFor(levelId, modelId);
      const el = this.rateForm.elements;
      el.levelId.value = levelId;
      el.modelId.value = modelId;
      el.salesPercent.value = rate ? rate.salesPercent : 0;
      el.trainingBonusPercent.value = rate ? rate.trainingBonusPercent : 0;
      el.ownDiscountPercent.value = rate?.ownDiscountPercent ?? "";
      el.ownDiscountPercent.placeholder = `wie Verkauf (${formatNumber(rate ? rate.salesPercent : 0)} %)`;
      this.querySelector("#rate-context").textContent = `${level.name} · ${model.name}`;
      this.rateModal.open();
    });
    // Placeholder follows the sales rate while typing; reset clears the override (follows again).
    this.rateForm.elements.salesPercent.addEventListener("input", (event) => {
      this.rateForm.elements.ownDiscountPercent.placeholder =
        `wie Verkauf (${formatNumber(Number(event.target.value) || 0)} %)`;
    });
    this.querySelector("#rate-own-reset").addEventListener("click", () => {
      this.rateForm.elements.ownDiscountPercent.value = "";
    });
    this.rateForm.addEventListener("submit", (event) => this.saveRate(event));
  }

  async load() {
    try {
      [this.levels, this.models, this.rates] = await Promise.all([
        apiFetch("/company/career-levels"),
        apiFetch("/company/commission-models"),
        apiFetch("/company/career-levels/rates"),
      ]);
    } catch (error) {
      this.levels = [];
      this.models = [];
      this.rates = [];
      this.levelTable.error = error.message;
      this.modelTable.error = error.message;
      return;
    }
    const lowestRank = this.levels[0]?.rank;
    this.levelTable.rows = this.levels.map((level) => ({
      rank: level.rank,
      name: level.name,
      threshold: `${formatNumber(level.qpThreshold)} QP`,
      partners: level.partnerCount,
      actions: `<div class="row-actions">
        <button type="button" class="row-actions__secondary" data-edit-level="${level.id}">Bearbeiten</button>`
        + (level.rank === lowestRank || level.partnerCount > 0 ? ""
          : `<button type="button" class="button-ghost row-actions__delete" data-delete-level="${level.id}">Löschen</button>`)
        + "</div>",
    }));
    this.modelTable.rows = this.models.map((model) => ({
      code: model.code,
      name: model.name,
      threshold: model.ownDiscountThresholdPp == null ? "sofort" : `${formatNumber(model.ownDiscountThresholdPp)} PP`,
      activeLabel: model.active ? "Aktiv" : "Deaktiviert",
      actions: `<button type="button" class="row-actions__secondary" data-edit-model="${model.id}">Bearbeiten</button>`,
    }));
    this.renderMatrix();
  }

  rateFor(levelId, modelId) {
    return this.rates.find((rate) => String(rate.levelId) === String(levelId)
      && String(rate.commissionModelId) === String(modelId));
  }

  renderMatrix() {
    const matrix = this.querySelector("#rate-matrix");
    const hint = this.querySelector("#rate-hint");
    if (this.models.length === 0 || this.levels.length === 0) {
      matrix.columns = [{ key: "level", label: "Stufe" }];
      matrix.rows = [];
      hint.textContent = "Sätze lassen sich eintragen, sobald es Stufen und Provisionsmodelle gibt.";
      return;
    }
    // Risk note of the design: commission stays 0 until rates are entered.
    const missing = this.models.filter((model) => model.active
      && !this.rates.some((rate) => rate.commissionModelId === model.id));
    hint.textContent = missing.length > 0
      ? `Provisionssätze fehlen für: ${missing.map((model) => model.name).join(", ")}. Ohne Satz wird 0 % gebucht.`
      : "Verkaufsanteil in Prozent der PP je Stufe und Modell. Ohne Eintrag gilt 0 %. "
        + "Der Eigenrabatt gilt für Bestellungen des Partners für sich selbst.";
    hint.classList.toggle("page-hint--warning", missing.length > 0);
    matrix.columns = [
      { key: "level", label: "Stufe", mobile: "title" },
      ...this.models.map((model) => ({
        // data-table does not escape header labels; model names are company input.
        key: `model${model.id}`, label: escapeHtml(model.active ? model.name : `${model.name} (deaktiviert)`), html: true,
      })),
    ];
    matrix.emptyMessage = "Noch keine Stufen angelegt.";
    matrix.rows = this.levels.map((level) => {
      const row = { level: level.name };
      for (const model of this.models) {
        const rate = this.rateFor(level.id, model.id);
        const label = rate
          ? `${formatNumber(rate.salesPercent)} % · Bonus ${formatNumber(rate.trainingBonusPercent)} % · Eigenrabatt `
            + (rate.ownDiscountPercent == null ? `wie Verkauf (${formatNumber(rate.salesPercent)} %)`
              : `${formatNumber(rate.ownDiscountPercent)} %`)
          : "kein Satz";
        row[`model${model.id}`] = `<button type="button" class="button-link" data-rate="${level.id}:${model.id}"
          aria-label="Sätze für ${escapeHtml(level.name)} und ${escapeHtml(model.name)} bearbeiten">${label}</button>`;
      }
      return row;
    });
  }

  editLevel(id) {
    const level = this.levels.find((item) => String(item.id) === String(id));
    if (!level) return;
    const el = this.levelForm.elements;
    el.id.value = level.id;
    el.rank.value = level.rank;
    el.rank.disabled = true;
    el.name.value = level.name;
    el.qpThreshold.value = level.qpThreshold;
    this.levelModal.setAttribute("title", "Stufe bearbeiten");
    this.levelModal.open();
  }

  async deleteLevel(id) {
    try {
      await apiFetch(`/company/career-levels/${id}`, { method: "DELETE" });
      showToast("Stufe gelöscht.", "success");
      await this.load();
    } catch (error) {
      showToast(error.message, "error");
    }
  }

  async submit(form, request, success, modal) {
    const button = form.querySelector("button[type='submit']");
    button.disabled = true;
    try {
      await request();
      showToast(success, "success");
      modal.close();
      await this.load();
    } catch (error) {
      showToast(error.message, "error");
    } finally {
      button.disabled = false;
    }
  }

  saveLevel(event) {
    event.preventDefault();
    const el = this.levelForm.elements;
    const id = el.id.value;
    const body = { name: el.name.value, qpThreshold: Number(el.qpThreshold.value) };
    if (!id) body.rank = Number(el.rank.value);
    return this.submit(this.levelForm, () => apiFetch(id ? `/company/career-levels/${id}` : "/company/career-levels", {
      method: id ? "PUT" : "POST", body: JSON.stringify(body),
    }), id ? "Stufe aktualisiert." : "Stufe angelegt.", this.levelModal);
  }

  saveModel(event) {
    event.preventDefault();
    const el = this.modelForm.elements;
    const id = el.id.value;
    return this.submit(this.modelForm, () => apiFetch(id ? `/company/commission-models/${id}` : "/company/commission-models", {
      method: id ? "PUT" : "POST",
      body: JSON.stringify({
        code: el.code.value, name: el.name.value, active: el.active.checked,
        ownDiscountThresholdPp: el.ownDiscountThresholdPp.value === "" ? null : Number(el.ownDiscountThresholdPp.value),
      }),
    }), id ? "Provisionsmodell aktualisiert." : "Provisionsmodell angelegt.", this.modelModal);
  }

  saveRate(event) {
    event.preventDefault();
    const el = this.rateForm.elements;
    return this.submit(this.rateForm, () => apiFetch(`/company/career-levels/${el.levelId.value}/rates/${el.modelId.value}`, {
      method: "PUT",
      body: JSON.stringify({
        salesPercent: Number(el.salesPercent.value),
        trainingBonusPercent: Number(el.trainingBonusPercent.value),
        ownDiscountPercent: el.ownDiscountPercent.value === "" ? null : Number(el.ownDiscountPercent.value),
      }),
    }), "Sätze gespeichert.", this.rateModal);
  }
}

customElements.define("company-career-page", CompanyCareerPage);
