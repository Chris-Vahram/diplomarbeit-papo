// Own order "Eigenbestellung" (partner-own-order): the partner's own customer "Eigenbedarf"
// (origin SELF) and the own-discount preview. The server recalculates everything on submit.
import { escapeHtml } from "./html.js";

export const OWN_ORDER_LABEL = "Eigenbestellung";
export const OWN_CUSTOMER_LABEL = "Eigenbedarf";
export const OWN_DISCOUNT_NOTICE = "Eigenbestellung – Eigenrabatt wird abgezogen.";
export const OWN_DATA_LINK = "#/partner/profile";

export function isOwnCustomer(kunde) {
  return kunde?.origin === "SELF";
}

export function isOwnOrder(order) {
  return order?.purpose === "OWN";
}

export function ownOrderBadgeHtml(order) {
  return isOwnOrder(order)
    ? ` <span class="origin-badge origin-badge--own" title="Bestellung für den eigenen Bedarf">${OWN_ORDER_LABEL}</span>`
    : "";
}

// Missing own master data block an own order ("Bitte zuerst Ihre Stammdaten ergänzen.").
export function ownDataMissingHtml(kunde) {
  if (!kunde?.missingFields?.length) return "";
  const fields = escapeHtml(kunde.missingFields.join(", "));
  return `<a class="doi-badge doi-badge--open" href="${OWN_DATA_LINK}" title="Fehlt: ${fields}">Stammdaten ergänzen<span class="visually-hidden">: ${fields}</span></a>`;
}

const percent = new Intl.NumberFormat("de-DE", { maximumFractionDigits: 2 });

export function formatPercent(value) {
  return `${percent.format(Number(value ?? 0))} %`;
}

// The article as priced in an own order: net × (1 − rate/100) half up to four decimals, gross
// derived half up to cents (same rule as OrderItem.applyOwnDiscount); no commission.
export function ownProduct(product) {
  if (product.noZonePrice) return product;
  const rate = Number(product.ownDiscountPercent ?? 0);
  const rateUnits = Math.round(rate * 100);
  const netUnits = Math.round(Number(product.netPrice) * 10000);
  const discountedUnits = Math.round((netUnits * (10000 - rateUnits)) / 10000);
  const taxUnits = Math.round(Number(product.taxRatePercent) * 100);
  const grossCents = Math.round((discountedUnits * (10000 + taxUnits)) / 1000000);
  return {
    ...product,
    undiscountedPrice: product.price,
    price: grossCents / 100,
    netPrice: discountedUnits / 10000,
    expectedRatePercent: 0,
    ownDiscountNote: ownDiscountNote(product),
  };
}

// Short line under the article name in cart and review.
export function ownDiscountNote(product) {
  if (product.ownDiscountMissingPp != null) {
    return `Kein Eigenrabatt: noch ${percent.format(Number(product.ownDiscountMissingPp))} PP bis zur Schwelle.`;
  }
  const rate = Number(product.ownDiscountPercent ?? 0);
  return rate > 0 ? `${formatPercent(rate)} Eigenrabatt` : "Kein Eigenrabatt";
}
