// Shared address sub-form: four grouped <form-field> inputs (street incl. house number,
// postalCode, city, country; postal-address spec) composing into the structured Address shape the
// backend expects (Kunde/Partner). One place to render/read/fill/require it so
// every address form (Kunde, Partner, manual company order) stays consistent.

// Option countries: [[code, name], ...] renders "Land" as a selection instead of free text
// (portal end customers: AT/DE only, add-customer-master-data D2/D9).
export const CUSTOMER_COUNTRIES = [["AT", "Österreich"], ["DE", "Deutschland"]];

export function addressFieldsHtml(prefix, required = true, { countries } = {}) {
  const req = required ? "required" : "";
  const country = countries
    ? `<form-field label="Land" name="${prefix}Country" ${req}><select>
        <option value="">Bitte wählen</option>
        ${countries.map(([code, name]) => `<option value="${code}">${name}</option>`).join("")}
      </select></form-field>`
    : `<form-field label="Land" name="${prefix}Country" ${req}></form-field>`;
  return `
    <div class="entity-form--grid address-fields" style="margin-top:0">
      <form-field class="form-field--wide" label="Straße und Hausnummer" name="${prefix}Street" ${req}></form-field>
      <form-field label="PLZ" name="${prefix}PostalCode" ${req}></form-field>
      <form-field label="Ort" name="${prefix}City" ${req}></form-field>
      ${country}
    </div>
  `;
}

export function readAddress(form, prefix) {
  return {
    street: form.elements[`${prefix}Street`].value,
    postalCode: form.elements[`${prefix}PostalCode`].value,
    city: form.elements[`${prefix}City`].value,
    country: form.elements[`${prefix}Country`].value,
  };
}

export function fillAddress(form, prefix, address) {
  form.elements[`${prefix}Street`].value = address?.street ?? "";
  form.elements[`${prefix}PostalCode`].value = address?.postalCode ?? "";
  form.elements[`${prefix}City`].value = address?.city ?? "";
  const country = form.elements[`${prefix}Country`];
  country.value = address?.country ?? "";
  // A stored value outside the selection (legacy free text) leaves "Bitte wählen".
  if (country.tagName === "SELECT" && country.selectedIndex < 0) country.value = "";
}

export function setAddressRequired(form, prefix, required) {
  for (const key of ["Street", "PostalCode", "City", "Country"]) {
    form.elements[`${prefix}${key}`].required = required;
  }
}
