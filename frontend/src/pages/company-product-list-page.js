import { apiFetch, apiDownload } from "../lib/api.js";
import { showToast } from "../components/toast-notice.js";
import { formatEuro } from "../lib/format.js";
import { priceStackHtml } from "../lib/price.js";
import { escapeHtml } from "../lib/html.js";

// Allowed USt rates (article-tax spec); the backend validates the same sets.
const TAX_RATES_DE = [
  { value: "", label: "Kein Preis für Deutschland" },
  { value: "19", label: "19 % (Normalsatz)" },
  { value: "7", label: "7 % (ermäßigt)" },
  { value: "0", label: "0 % (steuerfrei)" },
];
const PRODUCT_GROUPS = ["A", "B", "C", "D", "E"];
const TAX_RATES = [
  { value: "20", label: "20 % (Normalsatz)" },
  { value: "13", label: "13 % (ermäßigt)" },
  { value: "10", label: "10 % (ermäßigt)" },
  { value: "0", label: "0 % (steuerfrei)" },
];
const percentFormat = new Intl.NumberFormat("de-AT", { maximumFractionDigits: 2 });
import { resolveImageUrls } from "../lib/product-images.js";

class CompanyProductListPage extends HTMLElement {
  connectedCallback() {
    this.classList.add("area--company");
    this.innerHTML = `
      <div class="list-header">
        <h1>Artikelverwaltung</h1>
        <div class="list-header__actions">
          <a class="button-secondary" href="#/company/categories">Kategorien verwalten</a>
          <button type="button" class="button-secondary" id="export-products-btn">Export (Excel)</button>
          <button type="button" class="button-primary" id="new-product-btn">Neuer Artikel</button>
        </div>
      </div>
      <data-table id="product-table"></data-table>
      <modal-dialog id="product-modal" title="Neuer Artikel">
        <form id="product-form" class="entity-form entity-form--grid">
          <input type="hidden" name="id" />
          <form-field label="Artikelnummer" name="articleNumber" required maxlength="30"></form-field>
          <form-field label="Name" name="name" required></form-field>
          <form-field label="Nettopreis AT (€)" name="netPrice" type="number" step="0.0001" min="0" required></form-field>
          <form-field label="Steuersatz AT" name="taxRatePercent">
            <select name="taxRatePercent">
              ${TAX_RATES.map((r) => `<option value="${r.value}">${r.label}</option>`).join("")}
            </select>
          </form-field>
          <output class="price-preview form-field--wide" name="grossPreview" for="netPrice taxRatePercent" aria-live="polite"></output>
          <form-field label="Nettopreis DE (€, optional)" name="netPriceDe" type="number" step="0.0001" min="0"></form-field>
          <form-field label="Steuersatz DE" name="taxRateDe">
            <select name="taxRateDe">
              ${TAX_RATES_DE.map((r) => `<option value="${r.value}">${r.label}</option>`).join("")}
            </select>
          </form-field>
          <form-field label="PP (Provisionspunkte)" name="pp" type="number" step="0.01" min="0"></form-field>
          <form-field label="QP (Qualifikationspunkte)" name="qp" type="number" step="0.01" min="0"></form-field>
          <form-field label="Produktgruppe" name="productGroup">
            <select name="productGroup">
              ${PRODUCT_GROUPS.map((g) => `<option value="${g}">${g}${g === "E" ? " (ohne PP/QP)" : ""}</option>`).join("")}
            </select>
          </form-field>
          <form-field label="Provisionsmodell" name="commissionModelId">
            <select name="commissionModelId"><option value="">Keines (keine Provision)</option></select>
          </form-field>
          <form-field label="Fachbereich" name="specialistAreaId">
            <select name="specialistAreaId"><option value="">Kein Fachbereich</option></select>
          </form-field>
          <form-field label="Besitz qualifiziert" name="qualifiesOwnership">
            <select name="qualifiesOwnership">
              <option value="OFFEN">Offen</option>
              <option value="JA">Ja</option>
              <option value="NEIN">Nein</option>
            </select>
          </form-field>
          <form-field label="Einschulung erforderlich" name="requiresInstruction">
            <select name="requiresInstruction">
              <option value="OFFEN">Offen</option>
              <option value="JA">Ja</option>
              <option value="NEIN">Nein</option>
            </select>
          </form-field>
          <form-field class="form-field--wide" label="Beschreibung" name="description">
            <textarea name="description"></textarea>
          </form-field>
          <form-field label="Artikelkategorie" name="categoryId">
            <select name="categoryId"><option value="">Keine Artikelkategorie</option></select>
          </form-field>
          <image-chooser name="imageUrl" class="form-field--wide"></image-chooser>
          <label class="checkbox-field">
            <input type="checkbox" name="available" checked />
            Verfügbar
          </label>
          <div class="entity-form__actions">
            <button type="submit">Speichern</button>
          </div>
        </form>
      </modal-dialog>
    `;

    this.table = this.querySelector("#product-table");
    this.table.columns = [
      { key: "imageUrl", label: "Bild", image: true, mobile: "hide" },
      { key: "numberLabel", label: "Artikelnr.", mobile: "meta", html: true },
      { key: "name", label: "Name", mobile: "title" },
      { key: "priceLabel", label: "Preis inkl. USt", mobile: "amount", html: true },
      { key: "taxLabel", label: "USt" },
      { key: "category", label: "Artikelkategorie", mobile: "meta" },
      { key: "area", label: "Fachbereich" },
      { key: "model", label: "Provisionsmodell" },
      { key: "availableLabel", label: "Verfügbar", mobile: "status" },
      { key: "actions", label: "", html: true },
    ];
    this.table.emptyMessage = "Noch keine Artikel angelegt.";
    this.table.retry = () => this.load();
    this.table.searchKeys = ["name", "articleNumber"];
    this.table.pageSize = 20;

    this.modal = this.querySelector("#product-modal");
    this.form = this.querySelector("#product-form");
    this.imageChooser = this.querySelector("image-chooser");

    this.querySelector("#new-product-btn").addEventListener("click", () => this.openCreate());
    this.querySelector("#export-products-btn").addEventListener("click", () =>
      apiDownload("/company/products/export", "PAPO-Artikel.xlsx").catch((error) => showToast(error.message, "error")));
    this.table.addEventListener("click", (event) => {
      const button = event.target.closest("[data-edit-id]");
      if (button) this.openEdit(button.dataset.editId);
    });
    this.form.addEventListener("submit", (event) => this.handleSubmit(event));
    this.form.addEventListener("input", () => this.renderGrossPreview());
    this.form.addEventListener("change", () => this.renderGrossPreview());

    this.load();
  }

  async load() {
    try {
      [this.products, this.categories, this.areas, this.models] = await Promise.all([
        apiFetch("/company/products"),
        apiFetch("/company/categories"),
        apiFetch("/company/specialist-areas"),
        apiFetch("/company/commission-models"),
      ]);
      const categories = [...new Set(this.products.map((p) => p.category).filter(Boolean))].sort();
      this.table.filters = [
        { key: "category", type: "select", label: "Artikelkategorie", options: categories.map((c) => ({ value: c, label: c })) },
        {
          key: "availableLabel",
          type: "select",
          label: "Verfügbar",
          options: [
            { value: "Ja", label: "Verfügbar" },
            { value: "Nein", label: "Nicht verfügbar" },
          ],
        },
      ];
      this.renderCategoryOptions();
      this.renderAreaOptions();
      this.renderModelOptions();
      const rows = this.products.map((p) => ({
        imageUrl: p.imageUrl ?? "",
        articleNumber: p.articleNumber ?? "",
        numberLabel: numberLabel(p.articleNumber),
        name: p.name,
        priceLabel: priceStackHtml(p.price, p.netPrice),
        taxLabel: `${percentFormat.format(p.taxRatePercent)} %`,
        category: p.category ?? "–",
        area: p.specialistAreaCode ?? "–",
        model: p.commissionModelName ?? "Keines",
        availableLabel: p.available ? "Ja" : "Nein",
        actions: `<button type="button" data-edit-id="${p.id}">Bearbeiten</button>`,
      }));
      this.table.rows = await resolveImageUrls(rows);
    } catch (error) {
      this.table.error = error.message;
    }
  }

  openCreate() {
    this.form.reset();
    this.form.elements.id.value = "";
    this.trainingFlagDefaults = { qualifiesOwnership: "OFFEN", requiresInstruction: "OFFEN" };
    this.renderCategoryOptions();
    this.renderAreaOptions("");
    this.renderModelOptions("");
    this.imageChooser.reset();
    this.form.elements.taxRatePercent.value = "20";
    this.form.elements.productGroup.value = "A";
    this.renderGrossPreview();
    this.modal.setAttribute("title", "Neuer Artikel");
    this.modal.open();
  }

  openEdit(id) {
    const product = this.products.find((p) => String(p.id) === String(id));
    if (!product) return;
    this.form.elements.id.value = product.id;
    const el = this.form.elements;
    // A placeholder number (PAPO-…) may stay until the real BMD number is known.
    el.articleNumber.value = product.articleNumber ?? "";
    el.name.value = product.name;
    el.netPrice.value = product.netPrice ?? "";
    el.taxRatePercent.value = String(Number(product.taxRatePercent));
    el.netPriceDe.value = product.netPriceDe ?? "";
    el.taxRateDe.value = product.taxRateDe == null ? "" : String(Number(product.taxRateDe));
    el.pp.value = product.pp ?? "";
    el.qp.value = product.qp ?? "";
    el.productGroup.value = product.productGroup ?? "A";
    this.renderAreaOptions(product.specialistAreaId ?? "");
    this.renderModelOptions(product.commissionModelId ?? "");
    const selection = (value) => value == null ? "OFFEN" : value ? "JA" : "NEIN";
    this.trainingFlagDefaults = {
      qualifiesOwnership: selection(product.qualifiesOwnership),
      requiresInstruction: selection(product.requiresInstruction),
    };
    for (const [name, value] of Object.entries(this.trainingFlagDefaults)) {
      el[name].value = value;
    }
    this.renderGrossPreview();
    this.form.elements.description.value = product.description ?? "";
    this.renderCategoryOptions(product.categoryId ?? "");
    this.imageChooser.value = product.imageUrl ?? "";
    this.form.elements.available.checked = product.available;
    this.modal.setAttribute("title", "Artikel bearbeiten");
    this.modal.open();
  }

  async handleSubmit(event) {
    event.preventDefault();
    const data = new FormData(this.form);
    const id = data.get("id");
    const optionalNumber = (key) => (data.get(key) === "" || data.get(key) == null ? null : Number(data.get(key)));
    const payload = {
      articleNumber: data.get("articleNumber"),
      name: data.get("name"),
      netPrice: Number(data.get("netPrice")),
      taxRatePercent: Number(data.get("taxRatePercent")),
      netPriceDe: optionalNumber("netPriceDe"),
      taxRateDe: optionalNumber("taxRateDe"),
      pp: optionalNumber("pp"),
      qp: optionalNumber("qp"),
      productGroup: data.get("productGroup"),
      specialistAreaId: optionalNumber("specialistAreaId"),
      commissionModelId: optionalNumber("commissionModelId"),
      description: data.get("description") || null,
      categoryId: data.get("categoryId") ? Number(data.get("categoryId")) : null,
      imageUrl: data.get("imageUrl") || null,
      available: this.form.elements.available.checked,
    };

    for (const [name, initial] of Object.entries(this.trainingFlagDefaults)) {
      if (data.get(name) !== initial) payload[name] = data.get(name);
    }

    const submit = this.form.querySelector('button[type="submit"]');
    if (submit.disabled) return;
    submit.disabled = true;
    try {
      if (id) {
        await apiFetch(`/company/products/${id}`, { method: "PUT", body: JSON.stringify(payload) });
        showToast("Artikel aktualisiert.", "success");
      } else {
        await apiFetch("/company/products", { method: "POST", body: JSON.stringify(payload) });
        showToast("Artikel angelegt.", "success");
      }
      this.modal.close();
      this.load();
    } catch (error) {
      showToast(error.message, "error");
    } finally {
      submit.disabled = false;
    }
  }

  // Live gross of the entered net price (article-tax spec: net is the master value).
  renderGrossPreview() {
    const output = this.form.elements.grossPreview;
    const raw = this.form.elements.netPrice.value;
    const net = Number(raw);
    if (raw === "" || !Number.isFinite(net) || net < 0) {
      output.textContent = "Der Bruttopreis wird aus dem Nettopreis berechnet.";
      return;
    }
    const rate = Number(this.form.elements.taxRatePercent.value);
    // Same rounding as ArticleTax.grossFromNet: per piece, half up to cents.
    const grossCents = Math.round(Math.round(net * 10000) * (100 + rate) / 10000);
    output.textContent = `Brutto ${formatEuro(grossCents / 100)} inkl. ${rate} % USt`;
  }

  // Commission models (commission-models spec): an inactive model stays selectable only where set.
  renderModelOptions(selectedId = this.form.elements.commissionModelId.value) {
    const select = this.form.elements.commissionModelId;
    select.innerHTML = `<option value="">Keines (keine Provision)</option>`;
    for (const model of this.models ?? []) {
      if (model.active || String(model.id) === String(selectedId)) {
        const option = document.createElement("option");
        option.value = model.id;
        option.textContent = `${model.name}${model.active ? "" : " (deaktiviert)"}`;
        select.appendChild(option);
      }
    }
    select.value = selectedId;
  }

  renderAreaOptions(selectedId = this.form.elements.specialistAreaId.value) {
    const select = this.form.elements.specialistAreaId;
    select.innerHTML = `<option value="">Kein Fachbereich</option>`;
    for (const area of this.areas ?? []) {
      if (area.active || String(area.id) === String(selectedId)) {
        const option = document.createElement("option");
        option.value = area.id;
        option.textContent = `${area.code} – ${area.name}${area.active ? "" : " (deaktiviert)"}`;
        select.appendChild(option);
      }
    }
    select.value = selectedId;
  }

  renderCategoryOptions(selectedId = this.form.elements.categoryId.value) {
    const select = this.form.elements.categoryId;
    select.innerHTML = `<option value="">Keine Artikelkategorie</option>`;
    for (const category of this.categories ?? []) {
      if (category.active || String(category.id) === String(selectedId)) {
        const option = document.createElement("option");
        option.value = category.id;
        option.textContent = `${category.name}${category.active ? "" : " (deaktiviert)"}`;
        select.appendChild(option);
      }
    }
    select.value = selectedId;
  }
}

function isPlaceholder(number) {
  return (number ?? "").toUpperCase().startsWith("PAPO-");
}

// Generated numbers from the migration are marked until a real BMD number is entered.
function numberLabel(number) {
  if (!number) return "–";
  return isPlaceholder(number)
    ? `${escapeHtml(number)} <span class="status-badge status-badge--reviewed">vorläufig</span>`
    : escapeHtml(number);
}

customElements.define("company-product-list-page", CompanyProductListPage);
