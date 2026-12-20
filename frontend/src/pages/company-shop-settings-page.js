import { apiFetch } from "../lib/api.js";
import { showToast } from "../components/toast-notice.js";
import { formatDateTime } from "../lib/format.js";
import "./shop-permissions-settings.js";

const MAX_RECIPIENTS = 5;
const INVALID_ADDRESS = "Bitte eine gültige E-Mail-Adresse eingeben.";

// "Shop-Einstellungen" (shop-settings spec): settings for all partner shops of the company:
// what partners may change in their shops (shop-permissions spec) and the review reminders.
class CompanyShopSettingsPage extends HTMLElement {
  #settings = null;

  connectedCallback() {
    this.classList.add("area--company");
    this.innerHTML = `
      <h1>Shop-Einstellungen</h1>
      <p class="page-intro">Diese Einstellungen gelten für alle Webshops Ihrer Partner.</p>
      <section class="settings-card" aria-labelledby="permissions-heading">
        <h2 id="permissions-heading">Anpassungen durch Partner</h2>
        <p class="settings-card__intro">Legen Sie fest, was Partner in ihrem Webshop selbst ändern dürfen und welche Änderungen Sie vorher prüfen. Was Sie festlegen, sehen Partner im Editor nicht; im Shop gilt dann Ihre Vorgabe. Eigene Werte der Partner bleiben erhalten und gelten wieder, wenn Sie einen Bereich freigeben.</p>
        <shop-permissions-settings hidden></shop-permissions-settings>
      </section>
      <section class="settings-card" aria-labelledby="reminder-heading">
        <h2 id="reminder-heading">Erinnerungen an offene Shop-Prüfungen</h2>
        <p class="settings-card__intro">Wartet eine Einreichung zu lange, erhalten die eingetragenen Adressen am Morgen eine E-Mail mit allen fälligen Prüfungen. Gezählt werden Arbeitstage (Montag bis Freitag ohne österreichische Feiertage) ab der ersten Einreichung.</p>
        <p id="settings-loading">Einstellungen werden geladen …</p>
        <form id="reminder-form" class="settings-form" novalidate hidden>
          <div class="settings-form__columns">
            <fieldset class="settings-form__group">
              <legend>Zeitpunkt</legend>
              <label class="checkbox-field"><input type="checkbox" name="reminderEnabled" /> Erinnerungen senden</label>
              <label class="settings-form__inline">Erinnern nach
                <input type="number" name="reminderAfterDays" min="1" max="20" required aria-describedby="after-hint" />
                Arbeitstagen
              </label>
              <p class="partner-form__hint" id="after-hint">1 bis 20 Arbeitstage.</p>
              <label class="checkbox-field"><input type="checkbox" name="repeat" /> Erinnerung wiederholen</label>
              <label class="settings-form__inline" id="repeat-days-field">alle
                <input type="number" name="reminderRepeatDays" min="1" max="20" />
                Arbeitstage, bis die Prüfung abgeschlossen ist
              </label>
            </fieldset>
            <fieldset class="settings-form__group">
              <legend>Empfänger (höchstens ${MAX_RECIPIENTS} E-Mail-Adressen)</legend>
              <div id="recipient-list" class="settings-form__recipient-list"></div>
              <button type="button" class="button-secondary" id="add-recipient">Adresse hinzufügen</button>
              <p class="settings-form__notice" id="no-recipient" role="status" hidden>Ohne E-Mail-Adresse werden keine Erinnerungen gesendet.</p>
            </fieldset>
          </div>
          <p class="trade-proof-card__error" id="settings-error" role="alert" hidden></p>
          <div class="entity-form__actions">
            <button type="submit">Speichern</button>
          </div>
          <p class="settings-form__audit" id="settings-audit"></p>
        </form>
        <div id="settings-load-error" hidden>
          <p class="trade-proof-card__error" role="alert" id="settings-load-message"></p>
          <button type="button" class="button-secondary" id="settings-retry">Erneut laden</button>
        </div>
      </section>
    `;
    this.form = this.querySelector("#reminder-form");
    this.form.addEventListener("submit", (event) => this.save(event));
    this.form.addEventListener("input", () => this.renderState());
    this.form.addEventListener("change", () => this.renderState());
    this.querySelector("#add-recipient").addEventListener("click", () => {
      this.addRecipient("");
      this.querySelector("#recipient-list input:last-of-type")?.focus();
    });
    this.querySelector("#recipient-list").addEventListener("click", (event) => {
      const remove = event.target.closest("[data-remove-recipient]");
      if (!remove) return;
      remove.closest(".settings-form__recipient").remove();
      this.renderState();
    });
    this.querySelector("#settings-retry").addEventListener("click", () => this.load());
    this.addEventListener("permissions-save", (event) => this.savePermissions(event.detail.permissions));
    this.load();
  }

  async load() {
    this.querySelector("#settings-loading").hidden = false;
    this.querySelector("#settings-load-error").hidden = true;
    try {
      this.fill(await apiFetch("/company/shop-settings"));
      this.form.hidden = false;
      this.querySelector("shop-permissions-settings").hidden = false;
    } catch (error) {
      this.querySelector("#settings-load-message").textContent = error.message;
      this.querySelector("#settings-load-error").hidden = false;
    } finally {
      this.querySelector("#settings-loading").hidden = true;
    }
  }

  fill(settings) {
    this.#settings = settings;
    this.querySelector("shop-permissions-settings").settings = settings;
    const { elements } = this.form;
    elements.reminderEnabled.checked = settings.reminderEnabled;
    elements.reminderAfterDays.value = settings.reminderAfterDays;
    elements.repeat.checked = settings.reminderRepeatDays != null;
    elements.reminderRepeatDays.value = settings.reminderRepeatDays ?? 2;
    this.querySelector("#recipient-list").innerHTML = "";
    const recipients = settings.recipients.length ? settings.recipients : [""];
    recipients.forEach((address) => this.addRecipient(address));
    this.querySelector("#settings-audit").textContent = settings.updatedAt
      ? `Zuletzt geändert am ${formatDateTime(settings.updatedAt)} von ${settings.updatedBy}.`
      : "Noch nicht gespeichert: es gelten die Standardwerte.";
    this.renderState();
  }

  addRecipient(value) {
    const list = this.querySelector("#recipient-list");
    const index = list.children.length + 1;
    const row = document.createElement("div");
    row.className = "settings-form__recipient";
    row.innerHTML = `
      <label class="form-field">
        <span class="form-field__label">E-Mail-Adresse ${index}</span>
        <input type="email" name="recipient" maxlength="254" autocomplete="email" />
        <span class="form-field__error" hidden></span>
      </label>
      <button type="button" class="button-ghost" data-remove-recipient aria-label="Adresse ${index} entfernen">Entfernen</button>`;
    row.querySelector("input").value = value;
    list.append(row);
    this.renderState();
  }

  renderState() {
    const { elements } = this.form;
    const enabled = elements.reminderEnabled.checked;
    elements.reminderAfterDays.disabled = !enabled;
    elements.repeat.disabled = !enabled;
    elements.reminderRepeatDays.disabled = !enabled || !elements.repeat.checked;
    this.querySelector("#repeat-days-field").hidden = !elements.repeat.checked;
    const inputs = [...this.querySelectorAll("#recipient-list input")];
    this.querySelector("#add-recipient").hidden = inputs.length >= MAX_RECIPIENTS;
    this.querySelector("#no-recipient").hidden = !enabled || inputs.some((input) => input.value.trim());
  }

  // Each address is checked by the browser's e-mail rule; the server checks again.
  readRecipients() {
    let valid = true;
    const recipients = [];
    for (const input of this.querySelectorAll("#recipient-list input")) {
      const error = input.parentElement.querySelector(".form-field__error");
      const value = input.value.trim();
      input.value = value;
      const bad = value && !input.checkValidity();
      error.textContent = bad ? INVALID_ADDRESS : "";
      error.hidden = !bad;
      input.setAttribute("aria-invalid", String(Boolean(bad)));
      if (bad) valid = false;
      else if (value) recipients.push(value);
    }
    return valid ? recipients : null;
  }

  // The reminders are sent as stored; only the matrix changes (one revision for both sections).
  async savePermissions(permissions) {
    const settings = this.#settings;
    const section = this.querySelector("shop-permissions-settings");
    if (this.savingPermissions) return;
    this.savingPermissions = true;
    section.querySelector("[data-action=save]").disabled = true;
    try {
      this.fill(await apiFetch("/company/shop-settings", {
        method: "PUT",
        body: JSON.stringify({
          reminderEnabled: settings.reminderEnabled,
          reminderAfterDays: settings.reminderAfterDays,
          reminderRepeatDays: settings.reminderRepeatDays,
          recipients: settings.recipients,
          permissions,
          revision: settings.revision,
        }),
      }));
      showToast("Anpassungen durch Partner gespeichert. Sie gelten ab sofort in allen Shops.", "success");
    } catch (error) {
      section.showError(error.message);
      section.querySelector("[data-action=save]").disabled = false;
    } finally {
      this.savingPermissions = false;
    }
  }

  async save(event) {
    event.preventDefault();
    const { elements } = this.form;
    const errorBox = this.querySelector("#settings-error");
    errorBox.hidden = true;
    const recipients = this.readRecipients();
    if (!recipients) {
      this.querySelector("#recipient-list [aria-invalid=true]")?.focus();
      return;
    }
    const after = Number(elements.reminderAfterDays.value);
    const repeat = elements.repeat.checked ? Number(elements.reminderRepeatDays.value) : null;
    if (!Number.isInteger(after) || after < 1 || after > 20 || (repeat !== null && (!Number.isInteger(repeat) || repeat < 1 || repeat > 20))) {
      errorBox.textContent = "Bitte Werte zwischen 1 und 20 Arbeitstagen eingeben.";
      errorBox.hidden = false;
      return;
    }
    const button = this.form.querySelector("button[type=submit]");
    button.disabled = true;
    try {
      this.fill(await apiFetch("/company/shop-settings", {
        method: "PUT",
        body: JSON.stringify({
          reminderEnabled: elements.reminderEnabled.checked,
          reminderAfterDays: after,
          reminderRepeatDays: repeat,
          recipients,
          permissions: null,
          revision: this.#settings.revision,
        }),
      }));
      showToast("Shop-Einstellungen gespeichert.", "success");
    } catch (error) {
      errorBox.textContent = error.message;
      errorBox.hidden = false;
    } finally {
      button.disabled = false;
    }
  }
}

customElements.define("company-shop-settings-page", CompanyShopSettingsPage);
