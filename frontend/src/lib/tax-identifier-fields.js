// Shared required business tax identifier form. The backend validates the
// country/type/value combination again; browser constraints only give quick,
// understandable feedback before submission.
// The value field follows the chosen type: label and example change, and it stays
// disabled until a type is chosen ("Bitte auswählen" is the required empty choice).
const VALUE_FIELD = {
  "": { label: "UID / Steuernummer", placeholder: "Zuerst Steuerart wählen" },
  VAT_ID: { label: "UID-Nummer", placeholder: "z. B. ATU12345678" },
  NATIONAL_TAX_ID: { label: "Steuernummer", placeholder: "z. B. 123456789" },
};

export function taxIdentifierFieldsHtml(prefix = "taxIdentifier") {
  return `
    <div class="entity-form--grid tax-identifier-fields" data-prefix="${prefix}">
      <form-field label="Steuerart" name="${prefix}Type" required>
        <select name="${prefix}Type">
          <option value="" disabled selected>Bitte auswählen</option>
          <option value="VAT_ID">Umsatzsteuer-ID (UID)</option>
          <option value="NATIONAL_TAX_ID">Steuernummer (Finanzamt)</option>
        </select>
      </form-field>
      <form-field label="Steuerland (ISO-Code)" name="${prefix}Country" required>
        <input name="${prefix}Country" maxlength="2" pattern="[A-Za-z]{2}" title="Bitte einen zweistelligen ISO-Ländercode eingeben." />
      </form-field>
      <form-field label="${VALUE_FIELD[""].label}" name="${prefix}Value" required>
        <input name="${prefix}Value" maxlength="64" autocomplete="off" disabled placeholder="${VALUE_FIELD[""].placeholder}" />
      </form-field>
      <p class="partner-form__hint">Keine UID (z. B. Kleinunternehmer)? Steuernummer des Finanzamts wählen.</p>
    </div>
  `;
}

function updateValueField(form, prefix) {
  const type = form.elements[`${prefix}Type`].value;
  const config = VALUE_FIELD[type] ?? VALUE_FIELD[""];
  const input = form.elements[`${prefix}Value`];
  input.disabled = !type;
  input.placeholder = config.placeholder;
  const label = input.closest("form-field")?.querySelector(".form-field__label");
  if (label) label.textContent = `${config.label} *`;
}

// Delegated once for every form that contains the fields (partner dialog, company profile).
document.addEventListener("change", (event) => {
  const group = event.target.closest?.(".tax-identifier-fields");
  if (group && event.target.matches("select")) updateValueField(event.target.form, group.dataset.prefix);
});

export function readTaxIdentifier(form, prefix = "taxIdentifier") {
  return {
    country: form.elements[`${prefix}Country`].value,
    type: form.elements[`${prefix}Type`].value,
    value: form.elements[`${prefix}Value`].value,
  };
}

export function fillTaxIdentifier(form, identifier, prefix = "taxIdentifier") {
  form.elements[`${prefix}Country`].value = identifier?.country ?? "";
  form.elements[`${prefix}Type`].value = identifier?.type ?? "";
  form.elements[`${prefix}Value`].value = identifier?.value ?? "";
  updateValueField(form, prefix);
}
