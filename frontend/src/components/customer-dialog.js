// <customer-dialog> - create/edit dialog for the partner's own Endkunden, shared by "Meine
// Endkunden" and the order wizard (add-customer-double-opt-in D10). With endpoint="/company/customers"
// the company edits a customer of its partners (company-endcustomer-overview D8); it never creates. Creation requires the e-mail
// and the four checkboxes (customer-double-opt-in spec); the customer then waits for its DOI.
// Master data per add-customer-master-data D9: type Privat/Firma, contact person, salutation,
// telephone, language, AT/DE country and an optional different delivery address.
// Events: "customer-saved" {customer, created, emailChanged}, "customer-create-unclear" {error}
// (POST outcome unknown) and "customer-check-list" (user asks to check the list after that).
import { apiFetch } from "../lib/api.js";
import { showToast } from "./toast-notice.js";
import { escapeHtml } from "../lib/html.js";
import { formatInstantDate } from "../lib/doi.js";
import {
  addressFieldsHtml, readAddress, fillAddress, setAddressRequired, CUSTOMER_COUNTRIES,
} from "../lib/address-fields.js";

const CHECK_MESSAGE = "Bitte bestätigen Sie diesen Punkt.";
// German messages for empty required fields instead of the browser's own wording.
const REQUIRED_MESSAGES = {
  companyName: "Bitte einen Firmennamen angeben.",
  salutation: "Bitte eine Anrede wählen.",
  firstName: "Bitte einen Vornamen angeben.",
  lastName: "Bitte einen Nachnamen angeben.",
  phone: "Bitte eine Telefonnummer angeben.",
  language: "Bitte eine Sprache wählen.",
  Street: "Bitte eine Straße angeben.",
  HouseNumber: "Bitte eine Hausnummer angeben.",
  PostalCode: "Bitte eine Postleitzahl angeben.",
  City: "Bitte einen Ort angeben.",
  Country: "Bitte Österreich oder Deutschland wählen.",
};
// Same rule as the server: digits, spaces, + / - ( ), at most 30 characters, at least six digits.
const PHONE = /^[0-9 +/()\-]{1,30}$/;
const LEGAL_TITLES = { privacy: "Datenschutzerklärung", withdrawal: "Widerrufsbelehrung", terms: "AGB" };

let consentTextsPromise = null;

function loadConsentTexts() {
  consentTextsPromise ??= apiFetch("/partner/customers/consent-texts").catch((error) => {
    consentTextsPromise = null;
    throw error;
  });
  return consentTextsPromise;
}

class CustomerDialog extends HTMLElement {
  connectedCallback() {
    if (this.dialog) return;
    this.endpoint = this.getAttribute("endpoint") ?? "/partner/customers";
    const id = `customer-dialog-${Math.random().toString(36).slice(2, 8)}`;
    this.innerHTML = `
      <dialog class="customer-create-dialog" aria-labelledby="${id}-title">
        <form class="entity-form entity-form--grid" novalidate>
          <div class="customer-create-dialog__header">
            <h2 id="${id}-title">Neuer Endkunde</h2>
            <button type="button" aria-label="Schließen" data-close>&times;</button>
          </div>
          <div class="customer-dialog__grid form-field--wide">
            <fieldset class="customer-type customer-dialog__span-4">
              <legend>Kundentyp *</legend>
              <div class="customer-type__options">
                <label class="radio-field"><input type="radio" name="customerType" value="PRIVAT" checked /> Privat</label>
                <label class="radio-field"><input type="radio" name="customerType" value="FIRMA" /> Firma</label>
              </div>
            </fieldset>
            <form-field class="customer-dialog__span-5" label="Firmenname" name="companyName" required data-company>
              <input type="text" maxlength="255" />
            </form-field>
            <form-field class="customer-dialog__span-3" label="Sprache" name="language" required><select>
              <option value="">Bitte wählen</option>
              <option value="DE" selected>Deutsch</option>
              <option value="EN">Englisch</option>
            </select></form-field>
            <fieldset class="customer-person customer-dialog__span-12">
              <legend data-person-legend>Person</legend>
              <div class="customer-person__row">
                <form-field label="Anrede" name="salutation" required><select>
                  <option value="">Bitte wählen</option>
                  <option value="HERR">Herr</option>
                  <option value="FRAU">Frau</option>
                  <option value="DIVERS">Divers</option>
                </select></form-field>
                <form-field label="Vorname" name="firstName" required></form-field>
                <form-field label="Nachname" name="lastName" required></form-field>
                <form-field label="E-Mail" name="email" type="email" required></form-field>
                <form-field label="Telefon" name="phone" type="tel" required></form-field>
              </div>
            </fieldset>
            <fieldset class="customer-address customer-dialog__span-6">
              <legend>Rechnungsadresse</legend>
              ${addressFieldsHtml("customerAddress", true, { countries: CUSTOMER_COUNTRIES, houseNumber: true })}
            </fieldset>
            <!-- Always shown so the dialog keeps its size; disabled until ticked (the checkbox in
                 the first legend stays usable). -->
            <fieldset class="customer-address customer-dialog__span-6" data-delivery disabled>
              <legend>
                <label class="checkbox-field">
                  <input type="checkbox" name="hasDeliveryAddress" />
                  <span>Lieferadresse weicht ab</span>
                </label>
              </legend>
              ${addressFieldsHtml("deliveryAddress", true, { countries: CUSTOMER_COUNTRIES, houseNumber: true })}
            </fieldset>
          </div>
          <p class="customer-dialog__created form-field--wide" data-created hidden></p>
          <p class="customer-dialog__hint form-field--wide" data-email-hint hidden>
            Die E-Mail-Adresse wurde geändert. Nach dem Speichern erhält der Endkunde eine neue
            Bestätigungs-E-Mail; Bestellungen sind bis zur Bestätigung gesperrt.
          </p>
          <fieldset class="consent-fields form-field--wide" data-consent>
            <legend>Ermächtigung und Zustimmung *</legend>
            <label class="checkbox-field">
              <input type="checkbox" name="authorization" />
              <span data-authorization-text></span>
            </label>
            ${["privacy", "withdrawal", "terms"].map((key) => `
              <label class="checkbox-field">
                <input type="checkbox" name="${key}" />
                <span data-consent-label="${key}"></span>
              </label>`).join("")}
            <div class="consent-text" data-legal-panel hidden>
              <div class="consent-text__header">
                <h3 data-legal-title></h3>
                <button type="button" class="button-secondary" data-legal-close>Schließen</button>
              </div>
              <div class="consent-text__body" data-legal-body></div>
            </div>
            <p class="customer-dialog__hint">
              Nach dem Speichern erhält der Endkunde eine E-Mail mit einem Bestätigungslink.
              Bestellungen sind erst nach der Bestätigung möglich.
            </p>
          </fieldset>
          <div class="customer-create-dialog__unconfirmed form-field--wide" data-unclear hidden>
            <p>Speicherstatus unklar. Bitte zuerst die Endkundenliste prüfen.</p>
            <button type="button" data-check-list>Liste prüfen</button>
          </div>
          <div class="entity-form__actions">
            <button type="button" data-close>Abbrechen</button>
            <button type="submit" class="button-primary">Speichern</button>
          </div>
        </form>
      </dialog>`;
    this.dialog = this.querySelector("dialog");
    this.form = this.querySelector("form");
    this.heading = this.querySelector(`#${id}-title`);
    this.consent = this.querySelector("[data-consent]");
    this.emailHint = this.querySelector("[data-email-hint]");
    this.unclear = this.querySelector("[data-unclear]");
    this.legalPanel = this.querySelector("[data-legal-panel]");
    this.companyField = this.querySelector("[data-company]");
    this.personLegend = this.querySelector("[data-person-legend]");
    this.delivery = this.querySelector("[data-delivery]");
    this.created = this.querySelector("[data-created]");
    this.pending = false;
    this.editing = null;
    this.opener = null;

    this.querySelectorAll("[data-close]").forEach((button) => button.addEventListener("click", () => this.close()));
    this.dialog.addEventListener("cancel", (event) => {
      event.preventDefault();
      this.close();
    });
    this.dialog.addEventListener("close", () => this.opener?.isConnected && this.opener.focus());
    this.form.addEventListener("submit", (event) => this.submit(event));
    this.form.addEventListener("change", (event) => {
      if (event.target.type === "checkbox") event.target.setCustomValidity("");
      if (event.target.name === "customerType") this.syncType();
      if (event.target.name === "hasDeliveryAddress") this.syncDelivery();
    });
    this.form.addEventListener("input", (event) => {
      if (event.target.name !== "email") event.target.setCustomValidity?.("");
    });
    this.form.elements.email.addEventListener("input", () => {
      const email = this.form.elements.email;
      email.setCustomValidity("");
      this.emailHint.hidden = !this.editing || sameEmail(email.value, this.editing.email);
    });
    this.querySelector("[data-check-list]").addEventListener("click", () => {
      this.close();
      this.dispatchEvent(new CustomEvent("customer-check-list", { bubbles: true }));
    });
    this.consent.addEventListener("click", (event) => {
      const link = event.target.closest("[data-legal]");
      if (link) this.showLegal(link.dataset.legal);
    });
    this.querySelector("[data-legal-close]").addEventListener("click", () => {
      this.legalPanel.hidden = true;
    });
  }

  get isOpen() {
    return this.dialog.open;
  }

  async openCreate(opener) {
    let texts;
    try {
      texts = await loadConsentTexts();
    } catch (error) {
      showToast(error.message, "error");
      return;
    }
    this.texts = texts;
    this.editing = null;
    this.opener = opener;
    this.heading.textContent = "Neuer Endkunde";
    this.form.reset();
    this.renderConsent(texts);
    this.setConsentActive(true);
    this.created.hidden = true;
    this.prepare();
  }

  // partnerName: the owning partner, shown read-only in the company dialog.
  openEdit(kunde, opener, partnerName = null) {
    this.editing = kunde;
    this.opener = opener;
    this.heading.textContent = "Endkunde bearbeiten";
    this.form.reset();
    const { elements } = this.form;
    elements.customerType.value = kunde.customerType === "FIRMA" ? "FIRMA" : "PRIVAT";
    elements.companyName.value = kunde.companyName ?? "";
    elements.salutation.value = kunde.salutation ?? "";
    elements.lastName.value = kunde.lastName;
    elements.firstName.value = kunde.firstName ?? "";
    fillAddress(this.form, "customerAddress", kunde.address);
    elements.hasDeliveryAddress.checked = Boolean(kunde.deliveryAddress);
    fillAddress(this.form, "deliveryAddress", kunde.deliveryAddress);
    elements.email.value = kunde.email ?? "";
    elements.phone.value = kunde.phone ?? "";
    // Legacy customers without language choose it again instead of a silent default.
    elements.language.value = kunde.language ?? "";
    const info = [kunde.createdAt
      ? `Angelegt am ${formatInstantDate(kunde.createdAt)}`
      : "Angelegt am: vor Einführung erfasst"];
    if (partnerName) info.unshift(`Partner: ${partnerName}`);
    // Partner dialog only: the company corrected this customer last (D8).
    if (!partnerName && kunde.lastChangedByRole === "COMPANY") {
      info.push(`Zuletzt von der Firma geändert am ${formatInstantDate(kunde.lastChangedAt)}`);
    }
    this.created.textContent = info.join(" · ");
    this.created.hidden = false;
    this.setConsentActive(false);
    this.prepare();
  }

  // "Firma" shows the required company name and labels the person as contact person.
  syncType() {
    const company = this.form.elements.customerType.value === "FIRMA";
    // Always shown (disabled for Privat), so the dialog keeps its size and layout.
    this.companyField.classList.toggle("is-inactive", !company);
    this.form.elements.companyName.required = company;
    this.form.elements.companyName.disabled = !company;
    this.personLegend.textContent = company ? "Kontaktperson" : "Person";
  }

  syncDelivery() {
    const different = this.form.elements.hasDeliveryAddress.checked;
    this.delivery.disabled = !different;
    setAddressRequired(this.form, "deliveryAddress", different);
  }

  focusFirst() {
    this.form.querySelector('input[name="customerType"]:checked').focus();
  }

  // Reopens the dialog with the entered values (after an unclear create outcome).
  resume() {
    this.dialog.showModal();
    this.focusFirst();
  }

  showUnclear() {
    this.unclear.hidden = false;
  }

  prepare() {
    this.unclear.hidden = true;
    this.emailHint.hidden = true;
    this.legalPanel.hidden = true;
    this.form.querySelectorAll("input, select").forEach((input) => input.setCustomValidity(""));
    this.syncType();
    this.syncDelivery();
    this.dialog.showModal();
    this.focusFirst();
  }

  close() {
    if (this.pending) return;
    this.dialog.close();
  }

  setConsentActive(active) {
    this.consent.hidden = !active;
    for (const name of ["authorization", "privacy", "withdrawal", "terms"]) {
      this.form.elements[name].required = active;
      this.form.elements[name].disabled = !active;
    }
  }

  renderConsent(texts) {
    const company = escapeHtml(texts.companyName);
    this.querySelector("[data-authorization-text]").textContent = texts.authorizationText;
    const label = (key, before, after) => {
      const link = texts[key]
        ? `<button type="button" class="link-button" data-legal="${key}">${LEGAL_TITLES[key]}</button>`
        : `${LEGAL_TITLES[key]} <span class="consent-placeholder">(noch nicht hinterlegt)</span>`;
      this.querySelector(`[data-consent-label="${key}"]`).innerHTML = `${before}${link}${after}`;
    };
    label("privacy", "Die ", ` von ${company} wurde der Person zur Kenntnis gebracht.`);
    label("withdrawal", "Die ", ` von ${company} wurde der Person zur Kenntnis gebracht.`);
    label("terms", "Die Person akzeptiert die ", ` von ${company}.`);
  }

  // Company texts are shown as plain text, never as HTML.
  showLegal(key) {
    this.querySelector("[data-legal-title]").textContent = LEGAL_TITLES[key];
    this.querySelector("[data-legal-body]").textContent = this.texts?.[key] ?? "";
    this.legalPanel.hidden = false;
    this.querySelector("[data-legal-close]").focus();
  }

  setPending(pending) {
    this.pending = pending;
    this.form.querySelectorAll("input, select, button").forEach((control) => {
      if (control.closest("[data-consent]") && this.consent.hidden) return;
      if (control.name === "companyName" && this.companyField.classList.contains("is-inactive")) return;
      control.disabled = pending;
    });
  }

  // German messages instead of the browser's own wording.
  validate() {
    const { elements } = this.form;
    for (const name of ["authorization", "privacy", "withdrawal", "terms"]) {
      const box = elements[name];
      box.setCustomValidity(box.required && !box.checked ? CHECK_MESSAGE : "");
    }
    for (const control of this.form.querySelectorAll("input, select")) {
      if (!control.name || control.type === "checkbox" || control.type === "radio" || control.name === "email") continue;
      const key = Object.keys(REQUIRED_MESSAGES).find((name) => control.name === name || control.name.endsWith(name));
      control.setCustomValidity(control.required && !control.value.trim() && key ? REQUIRED_MESSAGES[key] : "");
    }
    const phone = elements.phone.value.trim();
    if (phone && (!PHONE.test(phone) || phone.replace(/\D/g, "").length < 6)) {
      elements.phone.setCustomValidity("Bitte eine gültige Telefonnummer angeben.");
    }
    const email = elements.email;
    email.setCustomValidity(!email.value.trim()
      ? "Bitte eine E-Mail-Adresse angeben."
      : email.validity.typeMismatch ? "Bitte eine gültige E-Mail-Adresse angeben." : "");
    return this.form.reportValidity();
  }

  async submit(event) {
    event.preventDefault();
    if (this.pending || !this.validate()) return;
    const { elements } = this.form;
    const customerType = elements.customerType.value;
    const payload = {
      customerType,
      companyName: customerType === "FIRMA" ? elements.companyName.value.trim() : null,
      salutation: elements.salutation.value,
      lastName: elements.lastName.value,
      firstName: elements.firstName.value,
      address: readAddress(this.form, "customerAddress"),
      deliveryAddress: elements.hasDeliveryAddress.checked ? readAddress(this.form, "deliveryAddress") : null,
      email: elements.email.value.trim(),
      phone: elements.phone.value.trim(),
      language: elements.language.value,
    };
    const editing = this.editing;
    if (!editing) {
      payload.authorization = {
        authorization: elements.authorization.checked,
        privacy: elements.privacy.checked,
        withdrawal: elements.withdrawal.checked,
        terms: elements.terms.checked,
      };
    }
    this.setPending(true);
    try {
      const customer = editing
        ? await apiFetch(`${this.endpoint}/${editing.id}`, { method: "PUT", body: JSON.stringify(payload) })
        : await apiFetch(this.endpoint, { method: "POST", body: JSON.stringify(payload) });
      this.setPending(false);
      this.close();
      this.dispatchEvent(new CustomEvent("customer-saved", {
        bubbles: true,
        detail: { customer, created: !editing, emailChanged: Boolean(editing) && !sameEmail(payload.email, editing.email) },
      }));
    } catch (error) {
      this.setPending(false);
      showToast(error.message, "error");
      // PUT is idempotent and a rejected request (4xx) saved nothing, so both simply stay open;
      // a POST without answer or with a server error may still have saved.
      if (!editing && !(error.status >= 400 && error.status < 500)) {
        this.showUnclear();
        this.dispatchEvent(new CustomEvent("customer-create-unclear", { bubbles: true, detail: { error } }));
      }
    }
  }
}

function sameEmail(a, b) {
  return (a ?? "").trim().toLowerCase() === (b ?? "").trim().toLowerCase();
}

customElements.define("customer-dialog", CustomerDialog);
