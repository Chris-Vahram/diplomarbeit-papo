import { formatEuro, formatNumber } from "./format.js";

// Shared by the company "Provision" and partner "Meine Provision" pages (commission-ledger spec).
export const MOVEMENT_KIND_LABELS = {
  SALE: "Verkauf",
  CORRECTION: "Korrektur",
  POOL_IN: "Zufluss",
  POOL_USE: "Verwendung",
};

// Mandatory notice of the company specification (§10.3) wherever provisional values are shown.
export const PROVISIONAL_NOTICE = "Vorläufige Werte: PP, QP und Provisionen können sich bis zur endgültigen "
  + "Provisionsabrechnung durch Rücktritte, Retouren, Stornos und Korrekturen verändern.";

// Sums of a movement list, always labelled provisional.
export function sumsHtml(sums) {
  return `<span>PP: <strong>${formatNumber(sums.pp)}</strong></span>
    <span>QP: <strong>${formatNumber(sums.qp)}</strong></span>
    <span>Provision: <strong>${formatEuro(sums.amount)}</strong></span>
    <span class="provisional-label">vorläufig</span>`;
}

// Commission of one order: movement-based orders are provisional and have no single percent;
// legacy orders keep their stored percent (commission-ledger "Existing commission records").
export function commissionText(order) {
  if (order.commissionValue == null) return "–";
  if (order.commissionProvisional) return `${formatEuro(order.commissionValue)} (vorläufig)`;
  const percent = order.commissionPercentUsed == null ? "" : `${formatNumber(order.commissionPercentUsed)} % · `;
  return `${percent}${formatEuro(order.commissionValue)}`;
}

// Table label for order lists (amount column in €).
export function commissionCell(order) {
  if (order.commissionValue == null) return "–";
  return `${formatNumber(order.commissionValue)}${order.commissionProvisional ? " (vorläufig)" : ""}`;
}
