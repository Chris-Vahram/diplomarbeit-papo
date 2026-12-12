// Legal confirmation directly above „Bestellung aufgeben“ (order-legal-confirmation spec), shared by
// the partner wizard and the company's manual order. Wording and versions come from the server
// (GET /order-confirmation-texts); the links open the exact version on /rechtstexte/<art>/<version>.
import { apiFetch } from "./api.js";
import { escapeHtml } from "./html.js";

export const LEGAL_TEXTS_CHANGED = "Die Rechtstexte wurden geändert, bitte neu bestätigen.";

const KEYS = ["foreignAddress", "withdrawal", "terms"];
const MISSING_LABELS = {
  foreignAddress: "Berechtigung zur Bestellung an eine fremde Adresse",
  withdrawal: "Information über die Widerrufsbelehrung",
  terms: "Zustimmung zu den AGB",
};

export function loadConfirmationTexts() {
  return apiFetch("/order-confirmation-texts");
}

function legalLink(kind, ref, label) {
  return `<a href="/rechtstexte/${kind}/${encodeURIComponent(ref.version)}" target="_blank" rel="noopener">${label}</a>`;
}

// keep: ticks to keep on re-render (after a 409 only the first one stays).
export function confirmationBlockHtml(texts, keep = {}) {
  const placeholder = texts.terms.placeholder || texts.withdrawal.placeholder;
  const box = (key, label, extra = "") => `
    <label class="checkbox-field">
      <input type="checkbox" name="${key}" ${keep[key] ? "checked" : ""} />
      <span>${escapeHtml(label)}${extra}</span>
    </label>`;
  return `
    <fieldset class="consent-fields order-confirmation" data-order-confirmation>
      <legend>Bestätigung vor dem Absenden *</legend>
      <p class="order-confirmation__notice">${escapeHtml(texts.noticeText)}</p>
      ${placeholder ? `<p class="order-confirmation__placeholder">${escapeHtml(texts.placeholderNotice)}</p>` : ""}
      ${box("foreignAddress", texts.foreignAddressText)}
      ${box("withdrawal", texts.withdrawalText, ` (${legalLink("widerruf", texts.withdrawal, "Widerrufsbelehrung öffnen")})`)}
      ${box("terms", texts.termsText, ` (${legalLink("agb", texts.terms, "AGB öffnen")})`)}
      <p class="order-confirmation__missing" data-confirmation-missing aria-live="polite"></p>
    </fieldset>`;
}

function ticked(root) {
  return Object.fromEntries(KEYS.map((key) => [key, root.querySelector(`[data-order-confirmation] input[name="${key}"]`)?.checked ?? false]));
}

export function allConfirmed(root) {
  return Object.values(ticked(root)).every(Boolean);
}

// Keeps the submit button disabled and names what is still missing until all three are ticked.
export function wireConfirmation(root, submitButton) {
  const update = () => {
    const state = ticked(root);
    const missing = KEYS.filter((key) => !state[key]).map((key) => MISSING_LABELS[key]);
    submitButton.disabled = missing.length > 0;
    const hint = root.querySelector("[data-confirmation-missing]");
    if (hint) hint.textContent = missing.length ? `Noch offen: ${missing.join(", ")}.` : "";
  };
  root.querySelector("[data-order-confirmation]")?.addEventListener("change", update);
  update();
}

export function confirmationPayload(root, texts) {
  return { ...ticked(root), termsVersion: texts.terms.version, withdrawalVersion: texts.withdrawal.version };
}

export function isLegalTextsChanged(error) {
  return error?.status === 409 && error.message === LEGAL_TEXTS_CHANGED;
}
