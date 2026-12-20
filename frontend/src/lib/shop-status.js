import { escapeHtml } from "./html.js";

// Shared by the partner page "Mein Webshop", the company "Webshop" dialog and the
// "Webshop" row action of the partner table.
const STATUS = {
  NOT_ENABLED: { badge: "Nicht freigeschaltet", tone: "neutral",
    hint: "Die Webshop-Funktion ist für diesen Partner nicht freigeschaltet." },
  NOT_RELEASED: { badge: "In Bearbeitung", tone: "warning",
    hint: "Der Shop wurde noch nicht zur Prüfung eingereicht und ist daher noch nicht öffentlich." },
  IN_REVIEW: { badge: "In Prüfung", tone: "warning",
    hint: "Der Shop wartet auf die Prüfung durch das Unternehmen und geht erst nach der Freigabe online." },
  ONLINE: { badge: "Online", tone: "online",
    hint: "Der Shop ist öffentlich erreichbar." },
  OFFLINE_COMPANY: { badge: "Offline – vom Unternehmen", tone: "offline",
    hint: "Vom Unternehmen offline genommen." },
  OFFLINE_LEGAL: { badge: "Offline – Rechtstexte fehlen", tone: "offline",
    hint: "Im Firmenprofil fehlen Rechtstexte, daher ist der Shop offline." },
  OFFLINE_INACTIVE: { badge: "Offline – Partner inaktiv", tone: "offline",
    hint: "Der Partner ist deaktiviert, daher ist der Shop offline." },
  OFFLINE_NO_ARTICLES: { badge: "Offline – keine Artikel", tone: "offline",
    hint: "Keine freigeschalteten Artikel – Shop ist offline." },
};

export function shopStatusLabel(status) {
  return STATUS[status]?.badge ?? "Status unbekannt";
}

export function shopStatusHint(status) {
  return STATUS[status]?.hint ?? "";
}

// "unknown" when the status could not be loaded - shown neutrally, never as a signal colour.
export function shopStatusTone(status) {
  return STATUS[status]?.tone ?? "unknown";
}

export function shopStatusBadge(status) {
  return `<span class="shop-badge shop-signal--${shopStatusTone(status)}">${escapeHtml(shopStatusLabel(status))}</span>`;
}

// An open submission of an online or offline shop (shop-change-review): shown next to the status;
// "In Prüfung" already says it.
export const PENDING_MARKER = "Änderung in Prüfung";

export function showsPendingMarker(status, pendingReview) {
  return Boolean(pendingReview) && status !== "IN_REVIEW" && status !== "NOT_ENABLED";
}

// Partner table row action: a real button in the shop's signal colour.
export function shopActionButton(partnerId, status, pendingReview = false) {
  const marker = showsPendingMarker(status, pendingReview);
  const label = escapeHtml(shopStatusLabel(status) + (marker ? `, ${PENDING_MARKER}` : ""));
  return `<button type="button" class="shop-action shop-signal--${shopStatusTone(status)}" data-shop-id="${escapeHtml(partnerId)}"
    title="Webshop: ${label}" aria-label="Webshop verwalten (Status: ${label})">Webshop${marker ? `<span class="shop-action__marker" aria-hidden="true">●</span>` : ""}</button>`;
}

// Why the partner's shop cannot be seen publicly right now, from the partner's view; null when
// it can. Used by the editor so "Veröffentlichen" never suggests visitors already see a page.
const NOT_VISIBLE = {
  NOT_RELEASED: "Ihr Shop ist noch nicht öffentlich sichtbar. Reichen Sie ihn zur Prüfung ein; nach der Freigabe durch das Unternehmen geht er online.",
  IN_REVIEW: "Ihr Shop ist noch nicht öffentlich sichtbar, weil er auf die Prüfung durch das Unternehmen wartet.",
  OFFLINE_COMPANY: "Ihr Shop ist derzeit nicht öffentlich sichtbar, weil das Unternehmen ihn offline genommen hat.",
  OFFLINE_LEGAL: "Ihr Shop ist derzeit nicht öffentlich sichtbar, weil das Unternehmen noch nicht alle Rechtstexte hinterlegt hat.",
  OFFLINE_INACTIVE: "Ihr Shop ist derzeit nicht öffentlich sichtbar, weil Ihr Partnerzugang deaktiviert ist.",
  OFFLINE_NO_ARTICLES: "Ihr Shop ist derzeit nicht öffentlich sichtbar, weil keine Artikel für Sie freigeschaltet sind.",
};

export function shopNotVisibleReason(shop) {
  if (!shop) return null;
  if (shop.status === "ONLINE") {
    return shop.publicEnabled === false
      ? "Ihr Shop ist freigegeben, öffentliche Shops sind auf dieser Umgebung aber noch deaktiviert."
      : null;
  }
  return NOT_VISIBLE[shop.status] ?? "Ihr Shop ist derzeit nicht öffentlich sichtbar.";
}

// Same URL locally and in production: tools/dev_frontend_server.py mirrors the Caddy rewrite.
export function shopPublicUrl(shop) {
  return `${location.origin}${shop.publicPath}`;
}

// Fills the shared status block (#shop-badge with the pending-review marker, #shop-hint, #shop-env-notice,
// #shop-reason[-text], #shop-link, #shop-details) inside `root` - same markup on partner
// page and company dialog. `publicEnabled` false = deployment-wide switch off: the shop
// status stays as stored, but nothing is publicly reachable on this environment.
export function renderShopStatus(root, shop) {
  const marker = showsPendingMarker(shop.status, shop.submission)
    ? ` <span class="shop-badge shop-badge--marker">${PENDING_MARKER}</span>` : "";
  root.querySelector("#shop-badge").innerHTML = shopStatusBadge(shop.status) + marker;
  const hint = root.querySelector("#shop-hint");
  hint.textContent = shop.status === "ONLINE" && shop.publicEnabled === false
    ? "Der Shop ist freigegeben und bereit; er wird erreichbar, sobald öffentliche Shops aktiviert sind."
    : shopStatusHint(shop.status);
  hint.hidden = false;
  root.querySelector("#shop-env-notice").hidden = shop.publicEnabled !== false;

  root.querySelector("#shop-reason").hidden = shop.status !== "OFFLINE_COMPANY" || !shop.offlineReason;
  root.querySelector("#shop-reason-text").textContent = shop.offlineReason ?? "";

  const url = shopPublicUrl(shop);
  const linkCell = root.querySelector("#shop-link");
  linkCell.innerHTML = "";
  if (shop.status === "ONLINE" && shop.publicEnabled !== false) {
    const link = document.createElement("a");
    link.href = url;
    link.target = "_blank";
    link.rel = "noopener";
    link.textContent = url;
    linkCell.append(link);
  } else {
    linkCell.textContent = `${url} (derzeit nicht erreichbar)`;
  }
  root.querySelector("#shop-details").hidden = false;
}
