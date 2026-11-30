// DOI status of portal Endkunden (customer-double-opt-in spec): German labels, badge markup and
// the order rule. Shop Endkunden have no DOI status and stay orderable.
import { escapeHtml } from "./html.js";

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
  if (kunde.dataIncomplete) return false;
  return kunde.origin === "SHOP" || kunde.doiStatus === "BESTAETIGT";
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

export function doiBadgeHtml(kunde) {
  const label = doiStatusLabel(kunde);
  if (!label) return "";
  const incomplete = kunde.dataIncomplete
    ? ` <span class="doi-badge doi-badge--expired">Daten unvollständig</span>`
    : "";
  return `<span class="doi-badge ${BADGE_CLASS[kunde.doiStatus]}">${escapeHtml(label)}</span>${incomplete}`;
}
