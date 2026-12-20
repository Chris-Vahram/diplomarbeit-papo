import { escapeHtml } from "../lib/html.js";
import { COLOR_ROLES } from "./block-schema.js";
import { findingsHtml } from "./assistant/assistant-view.js";

// "Design" tab (shop-builder spec "Design tab"): all theme colours with picker and hex input,
// heading and body font from the curated list. Edits dispatch "theme-change" ({ theme, key });
// the builder saves the draft and shows it in the preview. The design is part of the shop
// draft and goes live with "Shop veröffentlichen" (shop-publication spec). The design
// assistant's theme findings (contrast of the colour pairs) are listed and the colours marked.

const HEX = /^#[0-9a-f]{6}$/i;
// Form presets of the shop renderer (shop.css [data-form]); themes without form mean "klar".
const FORMS = [
  { id: "klar", label: "Klar", hint: "Hell und präzise: Foto neben dem Text, feine Linien." },
  { id: "handwerk", label: "Handwerk", hint: "Warm: Foto mit Textfeld, Artikel im Passepartout, runde Knöpfe." },
  { id: "kraeftig", label: "Kräftig", hint: "Markant: Foto über die ganze Breite, große Schrift, eckige Formen." },
];

class ShopDesignPanel extends HTMLElement {
  #theme = null;
  #fonts = [];
  #findings = [];
  // Parts the company lets the partner change ({ form, colors, fonts }); the others are left out.
  #allowed = { form: true, colors: true, fonts: true };

  // dto = ShopThemeDto from the server; draft = the editor's current theme draft.
  set data({ draft, fonts, findings = [], allowed = null }) {
    const first = this.#theme === null;
    const changed = allowed && JSON.stringify(allowed) !== JSON.stringify(this.#allowed);
    this.#theme = draft;
    this.#fonts = fonts;
    this.#findings = findings;
    if (allowed) this.#allowed = allowed;
    if (changed) this.#render();
    if (first || !this.contains(document.activeElement)) this.#render();
    this.#renderFindings();
  }

  // Keyboard focus on a colour named by a finding ("Zum Problem springen").
  focusColor(role) {
    const input = this.querySelector(`[data-color-hex="${CSS.escape(role)}"]`);
    input?.scrollIntoView({ block: "center", behavior: matchMedia("(prefers-reduced-motion: reduce)").matches ? "auto" : "smooth" });
    input?.focus({ preventScroll: true });
    input?.select();
  }

  #renderFindings() {
    const container = this.querySelector("[data-findings]");
    if (!container) return;
    container.hidden = !this.#findings.length;
    container.innerHTML = this.#findings.length ? findingsHtml(this.#findings) : "";
    const flagged = new Map();
    this.#findings.forEach((finding) => {
      if (finding.role && !flagged.has(finding.role)) flagged.set(finding.role, finding.severity);
    });
    this.querySelectorAll(".builder-color").forEach((row) => {
      const severity = flagged.get(row.querySelector("[data-color]")?.dataset.color);
      if (severity) row.dataset.flag = severity;
      else delete row.dataset.flag;
    });
    window.lucide?.createIcons();
  }

  connectedCallback() {
    this.addEventListener("input", this.#onInput);
    this.addEventListener("change", this.#onChange);
    if (this.#theme) this.#render();
  }

  #render() {
    if (!this.#theme) {
      this.innerHTML = `<p class="builder-empty">Design wird geladen …</p>`;
      return;
    }
    const fontOptions = (selected) => this.#fonts
      .map((font) => `<option value="${escapeHtml(font.id)}"${font.id === selected ? " selected" : ""}>${escapeHtml(font.family)}</option>`)
      .join("");
    this.innerHTML = `
      <h3 class="builder-panel__title">Design</h3>
      <p class="builder-hint">Form, Farben und Schriften gelten für alle Seiten. Einzelne Abschnitte können eigene Farben haben; die bleiben erhalten. Änderungen sehen Sie sofort in der Vorschau; öffentlich werden sie mit „Shop veröffentlichen“.</p>
      <div class="builder-props">
        ${this.#allowed.form ? `<h4 class="builder-props__group">Form</h4>
        <div class="builder-field"><label for="theme-form">Gestaltung von Kopfbereich, Karten und Knöpfen</label>
          <select id="theme-form" data-form>${FORMS.map((form) => `<option value="${form.id}"${form.id === (this.#theme.form ?? "klar") ? " selected" : ""}>${form.label}</option>`).join("")}</select></div>
        <p class="builder-hint" id="theme-form-hint">${escapeHtml(FORMS.find((form) => form.id === (this.#theme.form ?? "klar"))?.hint ?? "")}</p>` : ""}
        ${this.#allowed.colors ? `<h4 class="builder-props__group">Farben</h4>
        ${COLOR_ROLES.map(({ role, label }) => {
          const value = this.#theme.colors[role];
          return `<div class="builder-color is-overridden">
            <label for="theme-color-${role}">${escapeHtml(label)}</label>
            <input type="color" id="theme-color-${role}" data-color="${role}" value="${escapeHtml(value.toLowerCase())}" />
            <input type="text" data-color-hex="${role}" value="${escapeHtml(value.toUpperCase())}" maxlength="7" aria-label="${escapeHtml(label)} als Hex-Wert" />
          </div>`;
        }).join("")}` : ""}
        <div class="assistant-inline" data-findings hidden></div>
        ${this.#allowed.fonts ? `<h4 class="builder-props__group">Schriften</h4>
        <div class="builder-field"><label for="theme-heading-font">Überschriften</label>
          <select id="theme-heading-font" data-font="headingFont">${fontOptions(this.#theme.headingFont)}</select></div>
        <div class="builder-field"><label for="theme-body-font">Fließtext</label>
          <select id="theme-body-font" data-font="bodyFont">${fontOptions(this.#theme.bodyFont)}</select></div>
        <p class="builder-hint">Alle Schriften liegen auf dem PAPO-Server; Ihr Shop lädt nichts von fremden Anbietern nach.</p>` : ""}
      </div>`;
  }

  #emit(theme, key = null) {
    this.#theme = theme;
    this.dispatchEvent(new CustomEvent("theme-change", { detail: { theme, key }, bubbles: true }));
  }

  #setColor(role, value) {
    this.#emit({ ...this.#theme, colors: { ...this.#theme.colors, [role]: value.toUpperCase() } }, `theme:${role}`);
    const picker = this.querySelector(`[data-color="${role}"]`);
    if (!picker) return;
    picker.value = value.toLowerCase();
    const hex = this.querySelector(`[data-color-hex="${role}"]`);
    if (document.activeElement !== hex) hex.value = value.toUpperCase();
  }

  #onInput = (event) => {
    const target = event.target;
    if (target.dataset.color) this.#setColor(target.dataset.color, target.value);
    else if (target.dataset.colorHex && HEX.test(target.value)) this.#setColor(target.dataset.colorHex, target.value);
  };

  #onChange = (event) => {
    const target = event.target;
    if (target.dataset.form !== undefined) {
      this.#emit({ ...this.#theme, form: target.value });
      this.querySelector("#theme-form-hint").textContent = FORMS.find((form) => form.id === target.value)?.hint ?? "";
    } else if (target.dataset.font) {
      this.#emit({ ...this.#theme, [target.dataset.font]: target.value });
    } else if (target.dataset.colorHex && !HEX.test(target.value)) {
      target.value = this.#theme.colors[target.dataset.colorHex];
    }
  };
}

customElements.define("shop-design-panel", ShopDesignPanel);
