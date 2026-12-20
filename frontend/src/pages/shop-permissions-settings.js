import { escapeHtml } from "../lib/html.js";

// "Anpassungen durch Partner" on "Shop-Einstellungen" (shop-permissions spec): presets Basic and
// Advanced, one row per point with the switch "Partner darf ändern", the checkbox "Freigabe
// nötig" (only while the switch is on) and the company default, plus a column switch for
// "Freigabe nötig". The preset shown is derived from the modes ("Angepasst" otherwise).
//
// settings: ShopSettingsDto (permissions, options, affectedShops). Dispatches
// "permissions-save" ({ permissions }) after the confirmation naming the affected shops.

const PRESET_LABEL = { BASIC: "Basic", ADVANCED: "Advanced", CUSTOM: "Angepasst" };
const PRESET_HINT = {
  BASIC: "Partner ändern Texte, Artikelauswahl und Ansprechpartner; jede Änderung prüfen Sie vor der Veröffentlichung. Alles andere legen Sie fest.",
  ADVANCED: "Partner gestalten ihren Shop frei und veröffentlichen ohne Prüfung.",
};
// Basic-Light (endkundenshop-basic-mode): these three need review, all other points are set by the company.
const BASIC_EDITABLE = ["TEXTS", "ARTICLES", "CONTACT"];
const MAX_FREE_PAGES = 3;
// Default of the points that have a fixed rule instead of a value.
const FIXED_DEFAULT = {
  BLOCK_COLORS: "Keine eigenen Farben; es gelten die Farben des Shops.",
  STRUCTURE: "Abschnitte der gewählten Vorlagen",
  LAYOUT: "Aus der gewählten Vorlage",
  TEXTS: "Aus der gewählten Vorlage. Platzhalter: {Partnername}, {E-Mail}, {Telefon}, {Ort}",
  IMAGES: "Aus der gewählten Vorlage",
  ARTICLES: "Alle Artikel; hervorgehoben werden die ersten drei freigeschalteten Artikel.",
  CONTACT: "Stammdaten des Partners",
  NAVIGATION: "Menünamen und Reihenfolge der Pflichtseiten",
  SEO: "Keine Angaben",
};
const COLOR_LABEL = { primary: "Hauptfarbe", accent: "Akzentfarbe", background: "Seitenhintergrund", surface: "Flächen", text: "Text" };
const SLOT_LABEL = { HOME: "Startseite", ARTICLES: "Artikel", ARTICLE_DETAIL: "Artikeldetail" };
const HEX = /^#[0-9a-f]{6}$/i;

function presetMode(preset, point) {
  if (preset === "ADVANCED") return "FREE";
  return BASIC_EDITABLE.includes(point) ? "REVIEW" : "COMPANY";
}

function derive(permissions, points) {
  for (const preset of ["BASIC", "ADVANCED"]) {
    if (points.every((point) => permissions[point.id].mode === presetMode(preset, point.id))) return preset;
  }
  return "CUSTOM";
}

const options = (choices, selected) => choices
  .map((choice) => `<option value="${escapeHtml(choice.id)}"${choice.id === selected ? " selected" : ""}>${escapeHtml(choice.name)}</option>`)
  .join("");

class ShopPermissionsSettings extends HTMLElement {
  #settings = null;
  #permissions = null;
  #pendingPreset = null;

  set settings(value) {
    this.#settings = value;
    this.#permissions = structuredClone(value.permissions);
    this.#render();
  }

  get #points() {
    return this.#settings.options.points;
  }

  #render() {
    const preset = derive(this.#permissions, this.#points);
    const editable = this.#points.filter((point) => this.#permissions[point.id].mode !== "COMPANY");
    const allReview = editable.length > 0 && editable.every((point) => this.#permissions[point.id].mode === "REVIEW");
    this.innerHTML = `
      <fieldset class="permissions-presets">
        <legend>Vorgabe</legend>
        ${["BASIC", "ADVANCED"].map((id) => `<label class="permissions-presets__option">
          <input type="radio" name="preset" value="${id}"${preset === id ? " checked" : ""} />
          <span><strong>${PRESET_LABEL[id]}</strong><span class="permissions-presets__hint">${escapeHtml(PRESET_HINT[id])}</span></span>
        </label>`).join("")}
        <p class="permissions-presets__state" aria-live="polite">${preset === "CUSTOM"
          ? "<strong>Angepasst</strong> – Sie haben einzelne Punkte abweichend von einer Vorgabe eingestellt."
          : `Aktuell: <strong>${PRESET_LABEL[preset]}</strong>`}</p>
      </fieldset>
      <div class="permissions-table__wrap">
        <table class="permissions-table">
          <caption class="visually-hidden">Was Partner in ihrem Shop ändern dürfen</caption>
          <thead>
            <tr>
              <th scope="col">Bereich</th>
              <th scope="col">Partner darf ändern</th>
              <th scope="col">
                <label class="permissions-table__column-switch">
                  <input type="checkbox" role="switch" data-column-review${allReview ? " checked" : ""}${editable.length ? "" : " disabled"} />
                  Freigabe nötig
                </label>
              </th>
              <th scope="col">Vorgabe des Unternehmens</th>
            </tr>
          </thead>
          <tbody>${this.#points.map((point) => this.#rowHtml(point)).join("")}</tbody>
        </table>
      </div>
      <p class="trade-proof-card__error" id="permissions-error" role="alert" hidden></p>
      <div class="entity-form__actions">
        <button type="button" data-action="save">Anpassungen speichern</button>
      </div>
      <modal-dialog title="Vorgabe übernehmen" id="permissions-preset-dialog">
        <p id="permissions-preset-text"></p>
        <div class="entity-form__actions">
          <button type="button" class="button-secondary" data-close>Abbrechen</button>
          <button type="button" class="button-primary" id="permissions-preset-confirm">Übernehmen</button>
        </div>
      </modal-dialog>
      <modal-dialog title="Anpassungen speichern" id="permissions-save-dialog">
        <p>Die Änderungen gelten sofort in allen Shops Ihrer Partner, ohne erneute Prüfung.</p>
        <p><strong>${this.#affectedText()}</strong></p>
        <div class="entity-form__actions">
          <button type="button" class="button-secondary" data-close>Abbrechen</button>
          <button type="button" class="button-primary" id="permissions-save-confirm">Speichern</button>
        </div>
      </modal-dialog>`;
    this.#bind();
  }

  #affectedText() {
    const count = this.#settings.affectedShops;
    return `Betrifft ${count} ${count === 1 ? "Shop" : "Shops"}.`;
  }

  #rowHtml(point) {
    const { mode } = this.#permissions[point.id];
    const may = mode !== "COMPANY";
    return `<tr data-point="${point.id}">
      <th scope="row"><span class="permissions-table__label">${escapeHtml(point.label)}</span>
        <span class="permissions-table__desc">${escapeHtml(point.description)}</span></th>
      <td><label class="permissions-table__switch">
        <input type="checkbox" role="switch" data-may${may ? " checked" : ""} aria-label="${escapeHtml(point.label)}: Partner darf ändern" />
        <span>${may ? "Ja" : "Nein"}</span></label></td>
      <td>${may
        ? `<label class="permissions-table__switch"><input type="checkbox" data-review${mode === "REVIEW" ? " checked" : ""} aria-label="${escapeHtml(point.label)}: Freigabe nötig" /><span>${mode === "REVIEW" ? "Ja" : "Nein"}</span></label>`
        : `<span class="permissions-table__none">–</span>`}</td>
      <td>${this.#defaultHtml(point)}</td>
    </tr>`;
  }

  #defaultHtml(point) {
    const value = this.#permissions[point.id].default;
    const { options: choices } = this.#settings;
    switch (point.valueType) {
      case "FORM":
        return `<select data-default="form" aria-label="Gestaltungsstil">${options(choices.forms, value)}</select>`;
      case "COLORS":
        return `<div class="permissions-colors">${Object.entries(COLOR_LABEL).map(([role, label]) => `<label class="permissions-colors__item">
          <input type="color" data-color="${role}" value="${escapeHtml(String(value[role]).toLowerCase())}" aria-label="${escapeHtml(label)}" />
          <span>${escapeHtml(label)}</span></label>`).join("")}</div>`;
      case "FONTS":
        return `<div class="permissions-defaults">
          <label>Überschriften <select data-font="headingFont">${options(choices.fonts, value.headingFont)}</select></label>
          <label>Fließtext <select data-font="bodyFont">${options(choices.fonts, value.bodyFont)}</select></label></div>`;
      case "TEMPLATES":
        return `<div class="permissions-defaults">${Object.entries(choices.templates).map(([slot, list]) => `<label>${SLOT_LABEL[slot]}
          <select data-template="${slot}">${options(list, value[slot])}</select></label>`).join("")}
          <span class="permissions-table__desc">Legt auch Struktur, Layout, Texte und Bilder dieser Seiten fest, soweit Sie diese vorgeben.</span></div>`;
      case "MAX_PAGES":
        return `<label class="settings-form__inline">höchstens
          <input type="number" data-default="pages" min="0" max="${MAX_FREE_PAGES}" value="${Number(value)}" aria-label="Höchstzahl eigener Seiten" />
          eigene Seiten online</label>`;
      case "ON_OFF":
        return `<label class="checkbox-field"><input type="checkbox" data-default="inquiry"${value ? " checked" : ""} /> Anfrageformular auf der Startseite anzeigen</label>`;
      default:
        return `<span class="permissions-table__desc">${escapeHtml(FIXED_DEFAULT[point.id] ?? "")}</span>`;
    }
  }

  #bind() {
    this.querySelectorAll("[data-close]").forEach((button) =>
      button.addEventListener("click", () => {
        button.closest("modal-dialog").close();
        // A cancelled preset leaves the table and the radio buttons as they were.
        if (button.closest("#permissions-preset-dialog")) this.#render();
      }));
    this.querySelectorAll("input[name=preset]").forEach((radio) => radio.addEventListener("change", () => this.#choosePreset(radio.value)));
    this.querySelector("#permissions-preset-confirm").addEventListener("click", () => {
      this.querySelector("#permissions-preset-dialog").close();
      this.#applyPreset(this.#pendingPreset);
    });
    this.querySelector("[data-action=save]").addEventListener("click", () => this.#askSave());
    this.querySelector("#permissions-save-confirm").addEventListener("click", () => {
      this.querySelector("#permissions-save-dialog").close();
      this.dispatchEvent(new CustomEvent("permissions-save", { detail: { permissions: this.#permissions }, bubbles: true }));
    });
    this.querySelector("[data-column-review]").addEventListener("change", (event) => {
      for (const point of this.#points) {
        const entry = this.#permissions[point.id];
        if (entry.mode !== "COMPANY") entry.mode = event.target.checked ? "REVIEW" : "FREE";
      }
      this.#rerender();
    });
    this.querySelector("tbody").addEventListener("change", (event) => this.#onRowChange(event));
  }

  // Re-render keeps the focus on the same switch.
  #rerender() {
    const active = document.activeElement;
    const row = active?.closest?.("[data-point]")?.dataset.point;
    const kind = ["data-may", "data-review"].find((name) => active?.hasAttribute?.(name));
    const column = active?.hasAttribute?.("data-column-review");
    this.#render();
    if (column) this.querySelector("[data-column-review]")?.focus();
    else if (row && kind) {
      const scope = this.querySelector(`[data-point="${row}"]`);
      (scope?.querySelector(`[${kind}]`) ?? scope?.querySelector("[data-may]"))?.focus();
    }
  }

  #onRowChange(event) {
    const target = event.target;
    const id = target.closest("[data-point]")?.dataset.point;
    if (!id) return;
    const entry = this.#permissions[id];
    if (target.hasAttribute("data-may")) {
      entry.mode = target.checked ? (this.querySelector("[data-column-review]").checked ? "REVIEW" : "FREE") : "COMPANY";
      this.#rerender();
    } else if (target.hasAttribute("data-review")) {
      entry.mode = target.checked ? "REVIEW" : "FREE";
      this.#rerender();
    } else if (target.dataset.default === "form") {
      entry.default = target.value;
    } else if (target.dataset.color && HEX.test(target.value)) {
      entry.default = { ...entry.default, [target.dataset.color]: target.value.toUpperCase() };
    } else if (target.dataset.font) {
      entry.default = { ...entry.default, [target.dataset.font]: target.value };
    } else if (target.dataset.template) {
      entry.default = { ...entry.default, [target.dataset.template]: target.value };
    } else if (target.dataset.default === "pages") {
      const pages = Math.max(0, Math.min(MAX_FREE_PAGES, Math.round(Number(target.value) || 0)));
      target.value = pages;
      entry.default = pages;
    } else if (target.dataset.default === "inquiry") {
      entry.default = target.checked;
    }
  }

  // Presets set the modes and the maximum of free pages only; other defaults stay. A preset that
  // changes a mode asks first.
  #choosePreset(preset) {
    const changes = this.#points.filter((point) => this.#permissions[point.id].mode !== presetMode(preset, point.id)).length;
    if (!changes) {
      this.#applyPreset(preset);
      return;
    }
    this.#pendingPreset = preset;
    this.querySelector("#permissions-preset-text").textContent = `„${PRESET_LABEL[preset]}“ ändert ${changes === 1
      ? "einen Bereich" : `${changes} Bereiche`} in der Tabelle. Ihre Vorgaben (Farben, Schriften, Vorlagen) bleiben. Gespeichert wird erst mit „Anpassungen speichern“.`;
    const dialog = this.querySelector("#permissions-preset-dialog");
    dialog.addEventListener("modal-close", () => this.#render(), { once: true });
    dialog.open();
  }

  #applyPreset(preset) {
    for (const point of this.#points) this.#permissions[point.id].mode = presetMode(preset, point.id);
    this.#permissions.FREE_PAGES.default = preset === "BASIC" ? 0 : MAX_FREE_PAGES;
    this.#render();
  }

  #askSave() {
    this.querySelector("#permissions-error").hidden = true;
    this.querySelector("#permissions-save-dialog").open();
  }

  showError(message) {
    const error = this.querySelector("#permissions-error");
    error.textContent = message;
    error.hidden = false;
  }
}

customElements.define("shop-permissions-settings", ShopPermissionsSettings);
