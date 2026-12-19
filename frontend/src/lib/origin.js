// Order and Endkunde origin (order-management / customer-management "origin"): entered in the
// portal or created by a guest order in the partner's shop. Only shop records get a badge, so
// the lists stay quiet for the usual portal case; the filter offers both.
import { escapeHtml } from "./html.js";

export const ORIGIN_LABELS = { INTERNAL: "Portal", PORTAL: "Portal", SHOP: "Shop", SELF: "Eigenbedarf" };

// SELF = the partner's own customer "Eigenbedarf" (partner-own-order).
export function originBadgeHtml(origin) {
  if (origin === "SELF") return ` <span class="origin-badge origin-badge--own" title="Eigener Bedarf des Partners">Eigenbedarf</span>`;
  return origin === "SHOP" ? ` <span class="origin-badge" title="Über den Webshop bestellt">Shop</span>` : "";
}

// Name cell with badge; the raw name stays a separate row field for search and filters.
export function nameWithOriginHtml(name, origin) {
  return `${escapeHtml(name)}${originBadgeHtml(origin)}`;
}

// Filter values: "SHOP" or the portal value of the respective entity.
// `withOwn` adds "Eigenbedarf" for Endkunden lists.
export function originFilter(portalValue, { withOwn = false } = {}) {
  return {
    key: "origin",
    type: "select",
    label: "Herkunft",
    options: [
      { value: portalValue, label: "Portal" },
      { value: "SHOP", label: "Shop" },
      ...(withOwn ? [{ value: "SELF", label: "Eigenbedarf" }] : []),
    ],
  };
}

// Order purpose filter (partner-own-order "Own order badge and filter").
export const PURPOSE_FILTER = {
  key: "purpose",
  type: "select",
  label: "Art",
  options: [
    { value: "CUSTOMER", label: "Kundenbestellung" },
    { value: "OWN", label: "Eigenbestellung" },
  ],
};
