// Legal confirmation directly above „Bestellung aufgeben“ (order-legal-confirmation spec), shared by
// the partner wizard and the company's manual order. Wording and versions come from the server
// (GET /order-confirmation-texts); the links open the exact version on /rechtstexte/<art>/<version>.
import { apiFetch } from "./api.js";
import { escapeHtml } from "./html.js";

export const LEGAL_TEXTS_CHANGED = "Die Rechtstexte wurden geändert, bitte neu bestätigen.";

const KEYS = ["foreignAddress", "withdrawal", "terms"];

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
    <fieldset class="consent-fields legal-confirm" data-order-confirmation>
      <legend>Bestätigung vor dem Absenden *</legend>
      <p class="legal-confirm__notice">${escapeHtml(texts.noticeText)}</p>
      ${placeholder ? `<p class="legal-confirm__placeholder">${escapeHtml(texts.placeholderNotice)}</p>` : ""}
      ${box("foreignAddress", texts.foreignAddressText)}
      ${box("withdrawal", texts.withdrawalText, ` (${legalLink("widerruf", texts.withdrawal, "Widerrufsbelehrung öffnen")})`)}
      ${box("terms", texts.termsText, ` (${legalLink("agb", texts.terms, "AGB öffnen")})`)}
    </fieldset>`;
}

function ticked(root) {
  return Object.fromEntries(KEYS.map((key) => [key, root.querySelector(`[data-order-confirmation] input[name="${key}"]`)?.checked ?? false]));
}

export function allConfirmed(root) {
  return Object.values(ticked(root)).every(Boolean);
}

// Keeps the submit button disabled until all three are ticked.
export function wireConfirmation(root, submitButton) {
  const update = () => {
    // A hidden block (own order, partner-own-order) needs no ticks.
    const block = root.querySelector("[data-order-confirmation]");
    submitButton.disabled = !block?.closest("[hidden]") && !allConfirmed(root);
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
