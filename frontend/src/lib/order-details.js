import { commissionText } from "./commission.js";
// Reusable order-details markup (items, quantities, prices, Endkunde, partner,
// status) — shared by the company's and the partner's order-details overlay
// (order-management spec). Uses data the list endpoints already return, no new fetch.
import { escapeHtml } from "./html.js";
import { formatDate, orderCustomerDlHtml } from "./format.js";
import { itemsTableFragment } from "./order-form.js";
import { orderTotalsHtml } from "./price.js";
import { ORIGIN_LABELS } from "./origin.js";
import { formatPercent, isOwnOrder } from "./own-order.js";

const ACTOR_LABELS = { PARTNER: "Partner", COMPANY: "Firma" };

function versionLink(kind, version, label) {
  return `<a href="/rechtstexte/${kind}/${encodeURIComponent(version)}" target="_blank" rel="noopener">${label} ${escapeHtml(version)}</a>`;
}

// Company only (order-legal-confirmation spec): portal orders show their confirmation record or
// that they predate it; shop orders show nothing.
function confirmationHtml(order) {
  if (order.origin === "SHOP") return "";
  const c = order.confirmation;
  if (!c) return `<dt>Bestätigung</dt><dd>Keine Bestätigung (vor Einführung)</dd>`;
  const at = new Date(c.confirmedAt);
  const when = `${at.toLocaleDateString("de-AT", { day: "2-digit", month: "2-digit", year: "numeric" })} ${at.toLocaleTimeString("de-AT", { hour: "2-digit", minute: "2-digit" })}`;
  return `<dt>Bestätigung</dt><dd>Bestätigt am ${escapeHtml(when)} durch ${ACTOR_LABELS[c.actorRole] ?? escapeHtml(c.actorRole)} (${escapeHtml(c.login)})
    · ${versionLink("agb", c.termsVersion, "AGB-Fassung")} · ${versionLink("widerruf", c.withdrawalVersion, "Widerruf-Fassung")}</dd>`;
}

export function renderOrderDetailsHtml(order, { showPartner = false, showConfirmation = false } = {}) {
  const items = order.items.map((item) => ({
    name: item.ownDiscountPercent > 0 ? `${item.productName} (${formatPercent(item.ownDiscountPercent)} Eigenrabatt)` : item.productName,
    quantity: item.quantity,
    unitPrice: item.unitPriceSnapshot,
    unitNet: item.unitNetPrice,
    lineTotal: item.lineTotal,
    lineNet: item.lineNetTotal,
  }));

  return `
    <section class="order-details">
      <div class="print-document">
        <header class="print-letterhead print-only">
          <div class="print-letterhead__brand">PAPO</div>
          <div class="print-letterhead__title">Auftragsbeleg</div>
          <div class="print-letterhead__meta">
            <span class="print-letterhead__order-no">Bestellnummer ${order.id}</span>
            <span>${formatDate(order.orderDate)}</span>
          </div>
        </header>
        <dl class="profile-readonly">
          <dt>Bestellnummer</dt><dd>${order.id}</dd>
          <dt>Datum</dt><dd>${formatDate(order.orderDate)}</dd>
          ${showPartner ? `<dt>Partner</dt><dd>${escapeHtml(order.partnerName)}</dd>` : ""}
          ${orderCustomerDlHtml(order.customer)}
          <dt>Herkunft</dt><dd>${ORIGIN_LABELS[order.origin] ?? "Portal"}${order.origin === "SHOP" ? " (Bestellung im Webshop)" : ""}</dd>
          <dt>Art</dt><dd>${isOwnOrder(order) ? `Eigenbestellung · Eigenrabatt ${escapeHtml(String(order.ownDiscountValue ?? "0"))} € netto` : "Kundenbestellung"}</dd>
          ${isOwnOrder(order) && order.enteredByRole ? `<dt>Erfasst von</dt><dd>${ACTOR_LABELS[order.enteredByRole] ?? escapeHtml(order.enteredByRole)}${order.enteredByLogin ? ` (${escapeHtml(order.enteredByLogin)})` : ""}</dd>` : ""}
          <dt>Status</dt><dd><status-badge status="${order.status.toLowerCase()}"></status-badge></dd>
          ${showConfirmation ? confirmationHtml(order) : ""}
          ${order.commissionValue != null ? `<dt>Provision</dt><dd>${commissionText(order)}</dd>` : ""}
        </dl>
        ${itemsTableFragment(items)}
        ${orderTotalsHtml({ gross: order.orderValue, net: order.netValue, tax: order.taxValue })}
      </div>
      <button type="button" class="print-button" data-action="print">Beleg drucken</button>
    </section>
  `;
}
