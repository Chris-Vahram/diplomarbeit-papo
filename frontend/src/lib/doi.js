// DOI status of portal Endkunden (customer-double-opt-in spec): German labels, badge markup and
// the order rule. Shop Endkunden have no DOI status and stay orderable.
import { escapeHtml } from "./html.js";
import { hasValidCountry } from "./price-zone.js";

const dateFormat = new Intl.DateTimeFormat("de-AT", {
  day: "2-digit",
  month: "2-digit",
  year: "numeric",
  timeZone: "Europe/Vienna",
});

// Instant (ISO with time) -> "dd.MM.yyyy" in Austrian time.
export function formatInstantDate(iso) {
  return iso ? dateFormat.format(new Date(iso)) : "";
}

export function isOrderable(kunde) {
  // Own customer "Eigenbedarf": no DOI, only complete own master data (partner-own-order).
  if (kunde.origin === "SELF") return !kunde.missingFields?.length;
  if (kunde.dataIncomplete || !hasValidCountry(kunde)) return false;
  return kunde.origin === "SHOP" || kunde.doiStatus === "BESTAETIGT";
}

// Why a customer cannot be chosen for an order, "" when it can.
export function notOrderableReason(kunde) {
  if (isOrderable(kunde)) return "";
  if (kunde.origin === "SELF") return "Stammdaten ergänzen";
  if (kunde.dataIncomplete) return "Daten unvollständig";
  if (kunde.origin !== "SHOP" && kunde.doiStatus !== "BESTAETIGT") return doiStatusLabel(kunde);
  return "Land fehlt";
}

// Text of the status badge, or "" for shop Endkunden.
export function doiStatusLabel(kunde) {
  switch (kunde.doiStatus) {
    case "OFFEN":
      return `Wartet auf Bestätigung bis ${formatInstantDate(kunde.doiDeadline)}`;
    case "BESTAETIGT":
      return kunde.doiLegacy ? "Bestand vor DOI" : "Bestätigt";
    case "ABGELAUFEN":
      return kunde.reminderPossibleUntil
        ? `Abgelaufen – Reminder bis ${formatInstantDate(kunde.reminderPossibleUntil)} möglich`
        : `Abgelaufen – Reminder gesendet, Link gültig bis ${formatInstantDate(kunde.doiDeadline)}`;
    default:
      return "";
  }
}

const BADGE_CLASS = { OFFEN: "doi-badge--open", BESTAETIGT: "doi-badge--confirmed", ABGELAUFEN: "doi-badge--expired" };

// Short badge text plus the detail line below it (list column), so the pill never wraps.
function doiStatusParts(kunde) {
  switch (kunde.doiStatus) {
    case "OFFEN":
      return ["Wartet auf Bestätigung", `bis ${formatInstantDate(kunde.doiDeadline)}`];
    case "BESTAETIGT":
      return ["Bestätigt", kunde.doiLegacy ? "Bestand vor DOI" : ""];
    case "ABGELAUFEN":
      return ["Abgelaufen", kunde.reminderPossibleUntil
        ? `Reminder bis ${formatInstantDate(kunde.reminderPossibleUntil)} möglich`
        : `Reminder gesendet, Link gültig bis ${formatInstantDate(kunde.doiDeadline)}`];
    default:
      return ["", ""];
  }
}

// Sort rank for the list: open first, then expired, then confirmed.
export const DOI_SORT_RANK = { OFFEN: 1, ABGELAUFEN: 2, BESTAETIGT: 3 };

export function doiBadgeHtml(kunde) {
  const [label, detail] = doiStatusParts(kunde);
  if (!label) return "";
  const incomplete = kunde.dataIncomplete
    ? `<span class="doi-badge doi-badge--expired">Daten unvollständig</span>`
    : "";
  // Non-blocking hint for legacy master data (add-customer-master-data D6); the missing
  // fields are part of the accessible name and the tooltip.
  const missing = kunde.missingFields?.length
    ? `<span class="doi-badge doi-badge--open" title="Fehlt: ${escapeHtml(kunde.missingFields.join(", "))}">Angaben ergänzen<span class="visually-hidden">: ${escapeHtml(kunde.missingFields.join(", "))}</span></span>`
    : "";
  return `<span class="doi-status"><span class="doi-status__badges"><span class="doi-badge ${BADGE_CLASS[kunde.doiStatus]}">${escapeHtml(label)}</span>${incomplete}${missing}</span>`
    + (detail ? `<span class="doi-status__detail" title="${escapeHtml(detail)}">${escapeHtml(detail)}</span>` : "")
    + `</span>`;
}
