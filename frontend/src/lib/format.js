import { escapeHtml } from "./html.js";

// German (Austria) presentation formatting - the app is German-only, de-AT is
// hardcoded (design.md). Callers keep handling null/undefined (existing "–" fallbacks).

// For metric cards and inline text, e.g. "€ 391,80".
export function formatEuro(value) {
  return new Intl.NumberFormat("de-AT", { style: "currency", currency: "EUR" }).format(value);
}

// For table cells whose column header already carries "(€)", e.g. "38.940,20".
// de-DE (not de-AT) here: current ICU data groups plain (non-currency) de-AT
// numbers with a space, not a dot - de-DE reliably gives the dot-grouped,
// comma-decimal form the design/mockups actually show.
export function formatNumber(value) {
  return new Intl.NumberFormat("de-DE", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(value);
}

// Composes a structured Address (street incl. house number/postalCode/city/country) back
// into one display string for read-only contexts (dropdowns, confirmations, details).
export function formatAddress(address) {
  if (!address) return "";
  return `${address.street}, ${address.postalCode} ${address.city}, ${countryName(address.country)}`;
}

// Portal customers store AT/DE (add-customer-master-data D2); any other value is shown unchanged.
const COUNTRY_NAMES = { AT: "Österreich", DE: "Deutschland" };
export function countryName(value) {
  return COUNTRY_NAMES[value] ?? value ?? "";
}

export const SALUTATION_LABELS = { HERR: "Herr", FRAU: "Frau", DIVERS: "Divers" };

// Display name from the API (company name for "Firma"); fallback for older payloads.
export function customerName(kunde) {
  if (!kunde) return "";
  return kunde.displayName || [kunde.firstName, kunde.lastName].filter((part) => part?.trim()).join(" ");
}

// "z. Hd. Frau Anna Huber" below the company name; null for private customers.
export function customerContactLine(kunde) {
  if (kunde?.customerType !== "FIRMA") return null;
  const person = [SALUTATION_LABELS[kunde.salutation], kunde.firstName, kunde.lastName]
    .filter((part) => part?.trim()).join(" ");
  return person ? `z. Hd. ${person}` : null;
}

// One block "Rechnungs- und Lieferadresse" or two blocks "Rechnungsadresse" + "Lieferadresse"
// (customer-management "Different delivery address"); each block is a list of address lines.
export function customerAddressBlocks(kunde) {
  if (!kunde?.address) return [];
  return addressBlocks(kunde.address, kunde.deliveryAddress);
}

function addressLines(address) {
  return [address.street, `${address.postalCode} ${address.city}`, countryName(address.country)];
}

function addressBlocks(billing, delivery) {
  return delivery
    ? [{ label: "Rechnungsadresse", lines: addressLines(billing) },
      { label: "Lieferadresse", lines: addressLines(delivery) }]
    : [{ label: "Rechnungs- und Lieferadresse", lines: addressLines(billing) }];
}

const ADDRESS_FIELDS = ["street", "postalCode", "city", "country"];

// Same blocks for the customer stored with an order (order.customer, snapshot-order-addresses D2):
// one block when both addresses are equal; "Adresse nicht gespeichert" when none was stored.
export function orderCustomerDlHtml(customer) {
  const head = [customer?.displayName, customer?.contactLine].filter(Boolean).map(escapeHtml).join("<br>");
  const billing = customer?.billingAddress;
  const delivery = customer?.deliveryAddress;
  const same = billing && delivery && ADDRESS_FIELDS.every((field) => billing[field] === delivery[field]);
  const blocks = billing
    ? addressBlocks(billing, same ? null : delivery)
    : delivery ? [{ label: "Lieferadresse", lines: addressLines(delivery) }] : [];
  const blocksHtml = blocks.length
    ? blocks.map((block) => `<dt>${block.label}</dt><dd>${block.lines.map(escapeHtml).join("<br>")}</dd>`).join("")
    : `<dt>Adresse</dt><dd>Adresse nicht gespeichert</dd>`;
  return `<dt>Endkunde</dt><dd>${head}</dd>${blocksHtml}`;
}

// ISO "YYYY-MM-DD" -> "dd.MM.yyyy" (zero-padded). Parses the parts manually and
// builds a local Date (not `new Date(isoString)`, which parses as UTC midnight
// and can shift the displayed calendar day in negative-UTC-offset timezones).
export function formatDate(isoString) {
  const [year, month, day] = isoString.split("-").map(Number);
  return new Intl.DateTimeFormat("de-AT", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
  }).format(new Date(year, month - 1, day));
}

// ISO instant -> "14.01.2027, 10:12" in Austrian local time.
export function formatDateTime(isoInstant) {
  return new Intl.DateTimeFormat("de-AT", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
    timeZone: "Europe/Vienna",
  }).format(new Date(isoInstant));
}
