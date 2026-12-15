// Price zone of a portal order (snapshot-order-addresses D3/D4): zone DE when the customer's
// delivery country (its own delivery address, otherwise the billing address) is DE, else AT.
// The server applies the same rule and stays authoritative.
const VALID_COUNTRIES = ["AT", "DE"];

export function customerZone(kunde) {
  const delivery = kunde?.deliveryAddress ?? kunde?.address;
  return delivery?.country === "DE" ? "DE" : "AT";
}

// Billing and delivery address need AT/DE to be orderable, for portal and shop customers (D6).
export function hasValidCountry(kunde) {
  if (!kunde.address) return true;
  return VALID_COUNTRIES.includes(kunde.address.country)
    && (!kunde.deliveryAddress || VALID_COUNTRIES.includes(kunde.deliveryAddress.country));
}

// The article as priced in `zone`. In zone DE an article without DE prices is marked
// `noZonePrice` (shown as „Kein Preis für Deutschland“, not addable, not counted).
export function zoneProduct(product, zone) {
  if (zone !== "DE") return product;
  if (product.grossPriceDe == null) return { ...product, noZonePrice: true };
  return { ...product, price: product.grossPriceDe, netPrice: product.netPriceDe, taxRatePercent: product.taxRateDe };
}

export const NO_ZONE_PRICE = "Kein Preis für Deutschland";
export const ZONE_DE_NOTE = "Preise für Deutschland";
