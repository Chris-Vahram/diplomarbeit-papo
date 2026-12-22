import { apiFetch, apiDownload, apiFetchForm } from "../lib/api.js";
import { showToast } from "../components/toast-notice.js";
import { formatDate, formatNumber } from "../lib/format.js";
import { priceStackHtml } from "../lib/price.js";
import { escapeHtml } from "../lib/html.js";
import { addressFieldsHtml, readAddress, fillAddress } from "../lib/address-fields.js";
import { taxIdentifierFieldsHtml, readTaxIdentifier, fillTaxIdentifier } from "../lib/tax-identifier-fields.js";
import { createFormSteps } from "../lib/form-steps.js";
import { tradeRegisterIdentifierFieldsHtml, readTradeRegisterIdentifier, fillTradeRegisterIdentifier } from "../lib/trade-register-fields.js";
import { renderShopStatus, shopActionButton } from "../lib/shop-status.js";
import { eventLabel, REVIEW_KIND, submittedText } from "../lib/shop-review.js";
import { formatDateTime } from "../lib/format.js";
import { formatInstantDate } from "../lib/doi.js";

// Level change causes (career-levels spec), as shown in the history.
const LEVEL_CAUSE_LABELS = { AUTO: "Automatisch", MANUAL: "Manuell", MIGRATION: "Umstellung", START: "Anlage" };

// Derived training state per Fachbereich (add-partner-training-model D3); "Krönchen" = AKTUELL.
const TRAINING_STATE_LABELS = {
  KEINE: "Keine Schulung",
  GRUNDSCHULUNG: "Grundschulung",
  AKTUELL: "Aktuell (Krönchen)",
};

// Local calendar date as yyyy-mm-dd for the date input's max (no future trainings).
const todayIso = () => new Date().toLocaleDateString("sv-SE", { timeZone: "Europe/Vienna" });


// Partner dialog step (lib/form-steps.js): one topic per step, all steps stay in the form.
const formStep = (id, title, fields) => `
  <section class="form-step" data-step="${id}" data-title="${title}" aria-labelledby="partner-step-${id}" hidden>
    <h3 class="form-step__title" id="partner-step-${id}">${title}</h3>
    <div class="entity-form--grid">${fields}</div>
  </section>`;

class CompanyPartnerListPage extends HTMLElement {
  connectedCallback() {
    this.classList.add("area--company");
    this.innerHTML = `
      <div class="list-header">
        <h1>Partnerverwaltung</h1>
        <div class="list-header__actions">
          <button type="button" class="button-secondary" id="export-partners-btn">Export (Excel)</button>
          <button type="button" class="button-primary" id="new-partner-btn">Neuer Partner</button>
        </div>
      </div>
      <p class="review-counter" id="shop-review-counter" hidden>
        <a href="#/company/shop-reviews" id="shop-review-counter-link"></a>
      </p>
      <div class="selection-bar" id="partner-selection" role="group" aria-label="Mehrfachauswahl">
        <span class="selection-bar__count" id="selection-count" aria-live="polite">Keine Partner ausgewählt</span>
        <button type="button" class="button-ghost" id="select-filtered">Alle auswählen</button>
        <button type="button" class="button-ghost" id="clear-selection" hidden>Auswahl aufheben</button>
        <button type="button" class="button-primary" id="bulk-enable-shop" disabled>Webshop freischalten</button>
      </div>
      <data-table id="partner-table"></data-table>
      <modal-dialog id="shop-bulk-modal" title="Webshop freischalten">
        <div class="shop-bulk">
          <p id="shop-bulk-question" class="shop-bulk__question"></p>
          <p class="partner-form__hint" id="shop-bulk-note">Die Kennungen werden automatisch aus dem Partnernamen vorgeschlagen und lassen sich danach einzeln im „Webshop“-Dialog ändern. Bereits freigeschaltete Partner werden übersprungen.</p>
          <div id="shop-bulk-result" class="shop-bulk__result" aria-live="polite" hidden></div>
          <p id="shop-bulk-error" class="trade-proof-card__error" role="alert" hidden></p>
          <div class="shop-panel__actions">
            <button type="button" id="shop-bulk-confirm">Webshop freischalten</button>
            <button type="button" id="shop-bulk-cancel" class="row-actions__secondary">Abbrechen</button>
          </div>
        </div>
      </modal-dialog>
      <modal-dialog id="partner-modal" title="Neuer Partner" confirm-discard>
        <form id="partner-form" class="entity-form partner-form">
          <input type="hidden" name="id" />
          <ol class="form-steps"></ol>
          ${formStep("general", "Stammdaten", `
            <form-field label="Partnernummer" name="partnerNumber" required></form-field>
            <form-field label="Anrede" name="salutation">
              <select name="salutation">
                <option value="">Keine Angabe</option>
                <option value="HERR">Herr</option>
                <option value="FRAU">Frau</option>
                <option value="DIVERS">Divers</option>
              </select>
            </form-field>
            <form-field label="Titel vorne" name="titlePrefix" maxlength="50"></form-field>
            <form-field label="Vorname" name="firstName" required></form-field>
            <form-field label="Nachname" name="lastName" required></form-field>
            <form-field label="Titel hinten" name="titleSuffix" maxlength="50"></form-field>
            <form-field label="Firmenname (optional)" name="companyName"></form-field>
            <form-field label="E-Mail" name="email" type="email"></form-field>
            <form-field label="Telefon" name="phone"></form-field>
            <p class="partner-form__hint" id="partner-number-hint" hidden>
              Anmelden kann sich ein Partner nur über ein verknüpftes Login (Schaltfläche „Logins“). Eine Änderung der Partnernummer ändert daran nichts.
            </p>
            <label class="checkbox-field">
              <input type="checkbox" name="active" checked />
              Aktiv
            </label>`)}
          ${formStep("address", "Anschrift", addressFieldsHtml("address"))}
          ${formStep("tax", "Steuer", taxIdentifierFieldsHtml())}
          ${formStep("commission", "Karrierestufe & Notiz", `
            <form-field label="Karrierestufe" name="careerLevelId">
              <select name="careerLevelId"></select>
            </form-field>
            <p class="form-hint" id="career-level-hint"></p>
            <form-field class="form-field--wide" label="Interne Notiz" name="internalNote">
              <textarea name="internalNote" maxlength="4000" rows="3" placeholder="Nur für das Unternehmen sichtbar"></textarea>
            </form-field>`)}
          <section class="form-step" data-step="review" data-title="Übersicht" aria-labelledby="partner-step-review" hidden>
            <h3 class="form-step__title" id="partner-step-review">Übersicht</h3>
            <div class="form-review"></div>
          </section>
          <div class="entity-form__actions">
            <button type="button" class="button-secondary" data-step-back>Zurück</button>
            <button type="button" data-step-next>Weiter</button>
            <button type="submit">Speichern</button>
          </div>
        </form>
      </modal-dialog>
      <modal-dialog id="level-modal" title="Karrierestufe">
        <form id="level-form" class="entity-form">
          <p class="form-hint" id="level-current"></p>
          <form-field label="Neue Stufe" name="levelId">
            <select name="levelId" required></select>
          </form-field>
          <form-field class="form-field--wide" label="Grund" name="reason" required>
            <textarea name="reason" minlength="3" maxlength="500" rows="2"></textarea>
          </form-field>
          <div class="entity-form__actions"><button type="submit">Stufe ändern</button></div>
        </form>
        <h3>Verlauf</h3>
        <data-table id="level-history"></data-table>
        <h3>Eigenrabatt: PP-Startwert</h3>
        <p class="form-hint" id="own-start-current"></p>
        <form id="own-start-form" class="entity-form">
          <form-field label="PP-Startwert aus früheren Eigenkäufen" name="startPp" type="number" min="0" step="0.01" required></form-field>
          <form-field class="form-field--wide" label="Grund" name="reason" required>
            <textarea name="reason" minlength="3" maxlength="500" rows="2"></textarea>
          </form-field>
          <div class="entity-form__actions"><button type="submit">Startwert speichern</button></div>
        </form>
        <data-table id="own-start-history"></data-table>
      </modal-dialog>
      <modal-dialog id="logins-modal" title="Logins">
        <p>Verknüpft einen Keycloak-Benutzer mit diesem Partner. Die Keycloak-Benutzer-ID steht in der Keycloak-Administration beim Benutzer unter „ID“.</p>
        <ul class="login-list" id="login-list"></ul>
        <p class="form-hint">Ein Login mit Namen gehört einer Person, ohne Namen ist er ein gemeinsamer Login. Bitte Vor- und
          Nachnamen eintragen, keine Funktion wie „Büro“. Der Name lässt sich bei Tippfehlern ändern. Eine andere Person braucht einen eigenen Login.</p>
        <form id="login-form" class="entity-form">
          <form-field label="Keycloak-Benutzer-ID" name="oidcSubject" required></form-field>
          <form-field label="Name der Person (leer = gemeinsamer Login)" name="personName"><input name="personName" maxlength="120" autocomplete="off" /></form-field>
          <div class="entity-form__actions">
            <button type="submit">Verknüpfen</button>
          </div>
        </form>
      </modal-dialog>
      <modal-dialog id="enablement-modal" title="Artikel freischalten">
        <data-table id="enablement-table"></data-table>
      </modal-dialog>
      <modal-dialog id="proof-modal" title="Gewerbeberechtigungsnachweis">
        <div id="proof-content">
          <p id="proof-partner" class="page-intro"></p>
          <p id="proof-status" aria-live="polite">Nachweis wird geladen …</p>
          <p id="proof-error" class="trade-proof-card__error" role="alert" hidden></p>
          <button type="button" id="proof-retry" hidden>Erneut laden</button>
          <dl id="proof-metadata" class="profile-readonly" hidden></dl>
          <div class="entity-form__actions">
            <button type="button" id="proof-download" hidden>Nachweis herunterladen</button>
          </div>
          <form id="proof-review-form" class="entity-form" hidden>
            <input type="hidden" name="version" />
            <form-field label="Prüfstatus" name="status" required>
              <select name="status">
                <option value="ACCEPTED">Akzeptieren</option>
                <option value="REJECTED">Ablehnen</option>
              </select>
            </form-field>
            <form-field label="Ablehnungsgrund" name="rejectionReason" id="proof-rejection-field">
              <textarea name="rejectionReason" maxlength="1000" rows="4"></textarea>
            </form-field>
            <div class="entity-form__actions">
              <button type="submit">Prüfung speichern</button>
            </div>
          </form>
          <details id="proof-upload-details" class="proof-upload" hidden>
          <summary id="proof-upload-summary">Nachweis ersetzen …</summary>
          <form id="proof-upload-form" class="entity-form entity-form--grid">
            <h3 class="form-field--wide" id="proof-upload-heading">Nachweis für diesen Partner hochladen</h3>
            <p class="form-field--wide page-intro" id="proof-upload-intro"></p>
            ${tradeRegisterIdentifierFieldsHtml("proofRegister")}
            <label class="form-field form-field--wide">
              <span class="form-field__label">Datei (PDF, JPEG oder PNG; maximal 10 MiB) *</span>
              <input type="file" name="proofFile" accept="application/pdf,.pdf,image/jpeg,.jpg,.jpeg,image/png,.png" required />
            </label>
            <div class="entity-form__actions">
              <button type="submit" id="proof-upload-submit">Nachweis hochladen</button>
            </div>
          </form>
          </details>
        </div>
      </modal-dialog>
      <modal-dialog id="training-modal" title="Schulungen">
        <p id="training-partner" class="page-intro"></p>
        <p id="training-status" aria-live="polite"></p>
        <data-table id="training-table"></data-table>
        <form id="training-form" class="entity-form entity-form--grid">
          <h3 class="form-field--wide">Schulung eintragen</h3>
          <form-field label="Fachbereich" name="specialistAreaId" required>
            <select name="specialistAreaId" required></select>
          </form-field>
          <form-field label="Art" name="kind" required>
            <select name="kind" required>
              <option value="GRUNDSCHULUNG">Grundschulung</option>
              <option value="WIEDERHOLUNG">Wiederholung</option>
            </select>
          </form-field>
          <form-field label="Datum" name="trainedOn" required>
            <input type="date" name="trainedOn" required />
          </form-field>
          <div class="entity-form__actions form-field--wide">
            <button type="submit">Schulung eintragen</button>
          </div>
        </form>
        <h3>Eingetragene Schulungen</h3>
        <ul class="login-list" id="training-events"></ul>
        <form id="ownership-form" class="entity-form entity-form--grid">
          <h3 class="form-field--wide">Warenbesitz eintragen</h3>
          <p id="ownership-status" class="form-field--wide" aria-live="polite"></p>
          <form-field label="Qualifizierender Artikel" name="productId" required>
            <select name="productId" required></select>
          </form-field>
          <form-field label="Beginn" name="since" required>
            <input type="date" name="since" required />
          </form-field>
          <form-field label="Belegreferenz" name="proofReference" required>
            <input type="text" name="proofReference" maxlength="255" required />
          </form-field>
          <div class="entity-form__actions form-field--wide">
            <button type="submit">Warenbesitz eintragen</button>
          </div>
        </form>
        <h3>Warenbesitz und Historie</h3>
        <ul class="login-list" id="ownership-list"></ul>
      </modal-dialog>
      <modal-dialog id="shop-modal" title="Webshop">
        <div class="shop-panel shop-panel--dialog">
          <div class="shop-panel__head">
            <h3 id="shop-partner-name">Webshop</h3>
            <span id="shop-badge" aria-live="polite"></span>
          </div>
          <p id="shop-loading">Webshop wird geladen …</p>
          <p id="shop-hint" class="shop-panel__hint" hidden></p>
          <p id="shop-env-notice" class="shop-panel__env" hidden>Öffentliche Shops sind auf dieser Umgebung noch deaktiviert.</p>
          <div id="shop-reason" class="shop-panel__reason" hidden>
            <strong>Grund:</strong> <span id="shop-reason-text"></span>
          </div>
          <p id="shop-error" class="trade-proof-card__error" role="alert" hidden></p>
          <dl id="shop-details" class="profile-readonly shop-panel__details" hidden>
            <dt>Öffentlicher Link</dt><dd id="shop-link"></dd>
          </dl>

          <section id="shop-enable-section" class="shop-panel__section" hidden>
            <h4>Freischaltung</h4>
            <p id="shop-enable-info" class="shop-panel__enable-info" hidden></p>
            <form id="shop-enable-form" class="shop-panel__kennung" hidden>
              <input name="kennung" required maxlength="40" aria-label="Kennung" aria-describedby="shop-enable-kennung-hint" autocomplete="off" spellcheck="false" />
              <button type="submit">Webshop freischalten</button>
            </form>
            <p class="partner-form__hint" id="shop-enable-kennung-hint" hidden>Vorgeschlagene Kennung für den öffentlichen Link prüfen. 3–40 Zeichen: Kleinbuchstaben a–z, Ziffern und einzelne Bindestriche.</p>
            <div class="shop-panel__actions">
              <button type="button" id="shop-revoke-open" class="button-danger" hidden>Freischaltung zurücknehmen</button>
            </div>
            <div id="shop-revoke-confirm" class="shop-panel__confirm" role="group" aria-labelledby="shop-revoke-question" hidden>
              <p id="shop-revoke-question"><strong>Freischaltung wirklich zurücknehmen?</strong> Der Shop geht sofort offline und der Partner sieht „Mein Webshop“, „Anfragen“ und „Statistik“ nicht mehr. Alle Shop-Daten bleiben erhalten; nach erneuter Freischaltung muss der Partner den Shop wieder zur Prüfung einreichen.</p>
              <div class="shop-panel__actions">
                <button type="button" id="shop-revoke-confirm-btn" class="button-danger">Freischaltung zurücknehmen</button>
                <button type="button" id="shop-revoke-cancel" class="row-actions__secondary">Abbrechen</button>
              </div>
            </div>
          </section>

          <section id="shop-release-section" class="shop-panel__section" hidden>
            <h4>Prüfung und Freigabe</h4>
            <p id="shop-review-state" class="shop-panel__review"></p>
            <div class="shop-panel__actions">
              <a id="shop-review-link" class="button-primary" hidden>Einreichung prüfen</a>
              <button type="button" id="shop-takedown-open" class="button-danger" hidden>Offline nehmen</button>
            </div>
            <p id="shop-legal-hint" class="shop-panel__legal" hidden></p>
            <form id="shop-takedown-form" class="entity-form" hidden>
              <form-field label="Grund (für den Partner sichtbar)" name="reason" required>
                <textarea name="reason" minlength="10" maxlength="500" rows="3"></textarea>
              </form-field>
              <div class="shop-panel__actions">
                <button type="submit" class="button-danger">Shop offline nehmen</button>
                <button type="button" id="shop-takedown-cancel" class="row-actions__secondary">Abbrechen</button>
              </div>
            </form>
          </section>

          <section id="shop-kennung-section" class="shop-panel__section" hidden>
            <h4>Kennung</h4>
            <form id="shop-kennung-form" class="shop-panel__kennung">
              <input name="kennung" required maxlength="40" aria-label="Kennung" autocomplete="off" spellcheck="false" />
              <button type="submit">Speichern</button>
            </form>
            <p class="partner-form__hint">3–40 Zeichen: Kleinbuchstaben a–z, Ziffern und einzelne Bindestriche.</p>
            <p class="shop-panel__warning" id="shop-kennung-warning" hidden>Bisherige Links funktionieren dann nicht mehr.</p>
          </section>

          <section id="shop-history-section" class="shop-panel__section" hidden>
            <h4>Verlauf</h4>
            <ol class="shop-history" id="shop-history"></ol>
          </section>
        </div>
      </modal-dialog>
    `;

    this.table = this.querySelector("#partner-table");
    // Multi-selection for the bulk enablement: the page holds the selected ids, the column
    // renders each checkbox from them, so the state survives search, filter and paging.
    this.selectedPartnerIds = new Set();
    this.table.columns = [
      {
        key: "select",
        label: "Auswahl",
        html: true,
        render: (row) => `<input type="checkbox" class="row-select" data-select-partner="${row.partnerId}"
          aria-label="${escapeHtml(row.name)} auswählen" ${this.selectedPartnerIds.has(row.partnerId) ? "checked" : ""} />`,
      },
      { key: "partnerNumber", label: "Nr.", mobile: "meta" },
      { key: "name", label: "Name", mobile: "title" },
      { key: "careerLevel", label: "Karrierestufe", mobile: "meta" },
      { key: "statusBadge", label: "Status", html: true, mobile: "status" },
      { key: "proofStatus", label: "Nachweis" },
      { key: "actions", label: "", html: true },
    ];
    this.table.emptyMessage = "Noch keine Partner angelegt.";
    this.table.retry = () => this.load();
    this.table.searchKeys = ["name", "firstName", "lastName", "partnerNumber"];
    this.table.pageSize = 20;
    this.table.filters = [
      {
        key: "activeLabel",
        type: "select",
        label: "Status",
        options: [
          { value: "active", label: "Aktiv" },
          { value: "inactive", label: "Inaktiv" },
        ],
      },
      {
        key: "shopEnablement",
        type: "select",
        label: "Webshop",
        options: [
          { value: "enabled", label: "Freigeschaltet" },
          { value: "not-enabled", label: "Nicht freigeschaltet" },
        ],
      },
    ];

    this.modal = this.querySelector("#partner-modal");
    this.form = this.querySelector("#partner-form");
    this.partnerNumberHint = this.querySelector("#partner-number-hint");
    this.levelModal = this.querySelector("#level-modal");
    this.levelForm = this.querySelector("#level-form");
    this.levelHistory = this.querySelector("#level-history");
    this.levelHistory.columns = [
      { key: "date", label: "Datum", mobile: "meta" },
      { key: "change", label: "Änderung", mobile: "title" },
      { key: "cause", label: "Art" },
      { key: "reason", label: "Grund" },
      { key: "user", label: "Benutzer" },
    ];
    this.levelHistory.emptyMessage = "Noch keine Änderung.";
    this.levelForm.addEventListener("submit", (event) => this.changeLevel(event));
    this.ownStartForm = this.querySelector("#own-start-form");
    this.ownStartHistory = this.querySelector("#own-start-history");
    this.ownStartHistory.columns = [
      { key: "date", label: "Datum", mobile: "meta" },
      { key: "change", label: "Änderung", mobile: "title" },
      { key: "reason", label: "Grund" },
      { key: "user", label: "Benutzer" },
    ];
    this.ownStartHistory.emptyMessage = "Noch kein Startwert erfasst.";
    this.ownStartForm.addEventListener("submit", (event) => this.saveOwnStart(event));

    this.enablementModal = this.querySelector("#enablement-modal");
    this.enablementTable = this.querySelector("#enablement-table");
    this.enablementTable.columns = [
      { key: "name", label: "Name", mobile: "title" },
      { key: "priceLabel", label: "Preis inkl. USt", mobile: "amount", html: true },
      { key: "category", label: "Artikelkategorie", mobile: "meta" },
      { key: "enabledCheckbox", label: "Freigeschaltet", html: true, mobile: "status" },
    ];
    this.enablementTable.emptyMessage = "Noch keine Artikel angelegt.";
    this.proofModal = this.querySelector("#proof-modal");
    this.proofStatus = this.querySelector("#proof-status");
    this.proofError = this.querySelector("#proof-error");
    this.proofRetry = this.querySelector("#proof-retry");
    this.proofMetadata = this.querySelector("#proof-metadata");
    this.proofDownload = this.querySelector("#proof-download");
    this.proofReviewForm = this.querySelector("#proof-review-form");
    this.proofRetry.addEventListener("click", () => this.loadProof());
    this.proofDownload.addEventListener("click", () => this.downloadProof());
    this.proofReviewForm.addEventListener("submit", (event) => this.reviewProof(event));
    this.proofUploadForm = this.querySelector("#proof-upload-form");
    this.proofUploadDetails = this.querySelector("#proof-upload-details");
    this.proofRejectionField = this.querySelector("#proof-rejection-field");
    // Ablehnungsgrund only matters when rejecting.
    this.proofReviewForm.elements.status.addEventListener("change", () => this.syncRejectionField());
    this.proofUploadForm.addEventListener("submit", (event) => this.uploadProof(event));
    // Closing ends the dialog session: late responses can no longer act on a reopened dialog.
    this.proofModal.addEventListener("modal-close", () => {
      this.proofSession = (this.proofSession ?? 0) + 1;
      this.proofDownloadController?.abort();
      this.proofDownloadController = undefined;
    });
    this.trainingModal = this.querySelector("#training-modal");
    this.trainingStatus = this.querySelector("#training-status");
    this.trainingTable = this.querySelector("#training-table");
    this.trainingTable.columns = [
      { key: "area", label: "Fachbereich", mobile: "title" },
      { key: "stateLabel", label: "Schulungsstand", mobile: "status" },
      { key: "lastBasic", label: "Letzte Grundschulung", mobile: "meta" },
      { key: "lastRepetition", label: "Letzte Wiederholung", mobile: "meta" },
      { key: "activeOwnerships", label: "Aktiver Besitz" },
      { key: "entitlementLabel", label: "Einschulungsberechtigung" },
    ];
    this.trainingTable.emptyMessage = "Noch keine Fachbereiche angelegt (Stammdaten → Fachbereiche).";
    this.trainingForm = this.querySelector("#training-form");
    this.trainingEvents = this.querySelector("#training-events");
    this.ownershipForm = this.querySelector("#ownership-form");
    this.ownershipStatus = this.querySelector("#ownership-status");
    this.ownershipList = this.querySelector("#ownership-list");
    this.ownershipForm.addEventListener("submit", (event) => this.recordOwnership(event));
    this.ownershipList.addEventListener("submit", (event) => this.endOwnership(event));
    this.trainingForm.addEventListener("submit", (event) => this.recordTraining(event));
    this.trainingEvents.addEventListener("click", (event) => {
      const button = event.target.closest("[data-delete-training-id]");
      if (button) this.deleteTraining(button);
    });
    // Same dialog session rule as the proof dialog: closing invalidates late responses.
    this.trainingModal.addEventListener("modal-close", () => { this.trainingSession = (this.trainingSession ?? 0) + 1; });
    this.shopModal = this.querySelector("#shop-modal");
    this.shopKennungForm = this.querySelector("#shop-kennung-form");
    this.shopTakedownForm = this.querySelector("#shop-takedown-form");
    this.shopKennungForm.addEventListener("submit", (event) => this.changeShopKennung(event));
    this.shopEnableForm = this.querySelector("#shop-enable-form");
    this.shopEnableForm.addEventListener("submit", (event) => this.enableShop(event));
    this.querySelector("#shop-revoke-open").addEventListener("click", () => {
      this.querySelector("#shop-revoke-open").hidden = true;
      this.querySelector("#shop-revoke-confirm").hidden = false;
      this.querySelector("#shop-revoke-cancel").focus();
    });
    this.querySelector("#shop-revoke-cancel").addEventListener("click", () => this.renderShop(this.shop));
    this.querySelector("#shop-revoke-confirm-btn").addEventListener("click", () => this.revokeShop());

    this.table.addEventListener("change", (event) => {
      const box = event.target.closest("[data-select-partner]");
      if (!box) return;
      const id = Number(box.dataset.selectPartner);
      if (box.checked) this.selectedPartnerIds.add(id);
      else this.selectedPartnerIds.delete(id);
      this.renderSelection();
    });
    // "Alle auswählen" takes only the rows the current search and filters show.
    this.querySelector("#select-filtered").addEventListener("click", () => {
      for (const row of this.table.filteredRows) this.selectedPartnerIds.add(row.partnerId);
      this.table.render();
      this.renderSelection();
    });
    this.querySelector("#clear-selection").addEventListener("click", () => {
      this.selectedPartnerIds.clear();
      this.table.render();
      this.renderSelection();
    });
    this.shopBulkModal = this.querySelector("#shop-bulk-modal");
    this.querySelector("#bulk-enable-shop").addEventListener("click", () => this.openBulkEnable());
    this.querySelector("#shop-bulk-confirm").addEventListener("click", () => this.bulkEnableShops());
    this.querySelector("#shop-bulk-cancel").addEventListener("click", () => this.shopBulkModal.close());
    this.shopTakedownForm.addEventListener("submit", (event) => this.takeShopOffline(event));
    this.querySelector("#shop-takedown-open").addEventListener("click", () => {
      this.querySelector("#shop-takedown-open").hidden = true;
      this.shopTakedownForm.hidden = false;
      this.shopTakedownForm.elements.reason.focus();
    });
    this.querySelector("#shop-takedown-cancel").addEventListener("click", () => this.renderShop(this.shop));
    this.shopKennungForm.elements.kennung.addEventListener("input", () => {
      this.querySelector("#shop-kennung-warning").hidden =
        !this.shop?.releasedAt || this.shopKennungForm.elements.kennung.value === this.shop.kennung;
    });

    this.querySelector("#new-partner-btn").addEventListener("click", () => this.openCreate());
    this.querySelector("#export-partners-btn").addEventListener("click", () =>
      apiDownload("/company/partners/export", "PAPO-Partner.xlsx").catch((error) => showToast(error.message, "error")));
    this.table.addEventListener("click", (event) => {
      const editButton = event.target.closest("[data-edit-id]");
      if (editButton) this.openEdit(editButton.dataset.editId);
      const manageButton = event.target.closest("[data-manage-id]");
      if (manageButton) this.openEnablement(manageButton.dataset.manageId);
      const proofButton = event.target.closest("[data-proof-id]");
      if (proofButton) this.openProof(proofButton.dataset.proofId);
      const trainingButton = event.target.closest("[data-training-id]");
      if (trainingButton) this.openTraining(trainingButton.dataset.trainingId);
      const shopButton = event.target.closest("[data-shop-id]");
      if (shopButton) this.openShop(shopButton.dataset.shopId);
      const loginsButton = event.target.closest("[data-logins-id]");
      if (loginsButton) this.openLogins(loginsButton.dataset.loginsId);
      const levelButton = event.target.closest("[data-level-id]");
      if (levelButton) this.openLevel(levelButton.dataset.levelId);
    });
    this.loginsModal = this.querySelector("#logins-modal");
    this.loginList = this.querySelector("#login-list");
    this.loginForm = this.querySelector("#login-form");
    this.loginForm.addEventListener("submit", (event) => this.addLogin(event));
    this.loginList.addEventListener("click", (event) => {
      const button = event.target.closest("[data-revoke-login-id]");
      if (button) this.revokeLogin(button);
      const rename = event.target.closest("[data-rename-login-id]");
      if (rename) {
        const box = rename.parentElement.querySelector("[data-rename-box]");
        box.hidden = !box.hidden;
        if (!box.hidden) box.querySelector("input").focus();
      }
    });
    this.loginList.addEventListener("submit", (event) => {
      event.preventDefault();
      this.renameLogin(event.target);
    });
    this.formSteps = createFormSteps(this.form);
    this.form.addEventListener("submit", (event) => this.handleSubmit(event));
    this.enablementTable.addEventListener("change", (event) => {
      const checkbox = event.target.closest("[data-toggle-product-id]");
      if (checkbox) this.toggleEnablement(checkbox.dataset.toggleProductId, checkbox.checked);
    });

    this.load();
  }

  renderLevelOptions(select, selectedId) {
    select.innerHTML = (this.levels ?? []).map((level) =>
      `<option value="${level.id}">${escapeHtml(level.name)} (ab ${level.qpThreshold} QP)</option>`).join("");
    if (selectedId != null) select.value = String(selectedId);
  }

  async openLevel(partnerId) {
    const partner = this.partners.find((p) => String(p.id) === String(partnerId));
    if (!partner) return;
    this.levelPartnerId = partner.id;
    this.levelForm.reset();
    this.levelModal.setAttribute("title", `Karrierestufe – ${partner.name}`);
    this.querySelector("#level-current").textContent = `Aktuelle Stufe: ${partner.careerLevelName ?? "–"}`;
    this.renderLevelOptions(this.levelForm.elements.levelId, partner.careerLevelId);
    this.levelHistory.rows = [];
    this.ownStartForm.reset();
    this.ownStartHistory.rows = [];
    this.querySelector("#own-start-current").textContent = "";
    this.levelModal.open();
    await Promise.all([this.loadLevelHistory(), this.loadOwnStart()]);
  }

  // Own-purchase PP start value with history (partner-own-order, BR-27).
  renderOwnStart(view) {
    const { progress, history } = view;
    const thresholds = progress.thresholds.map((t) => (t.reached
      ? `${t.name}: Eigenrabatt aktiv`
      : `${t.name}: noch ${formatNumber(t.remainingPp)} PP`)).join(" · ");
    this.querySelector("#own-start-current").textContent =
      `Startwert ${formatNumber(progress.startPp)} PP, kumuliert ${formatNumber(progress.cumulativePp)} PP`
      + (thresholds ? ` · ${thresholds}` : "");
    this.ownStartForm.elements.startPp.value = progress.startPp;
    this.ownStartHistory.rows = history.map((entry) => ({
      date: formatInstantDate(entry.changedAt),
      change: `${formatNumber(entry.previousPp)} → ${formatNumber(entry.newPp)} PP`,
      reason: entry.reason,
      user: entry.changedBy,
    }));
  }

  async loadOwnStart() {
    try {
      this.renderOwnStart(await apiFetch(`/company/partners/${this.levelPartnerId}/own-purchase`));
    } catch (error) {
      this.ownStartHistory.error = error.message;
    }
  }

  async saveOwnStart(event) {
    event.preventDefault();
    const button = this.ownStartForm.querySelector("button[type='submit']");
    button.disabled = true;
    try {
      const view = await apiFetch(`/company/partners/${this.levelPartnerId}/own-purchase/start`, {
        method: "PUT",
        body: JSON.stringify({
          startPp: Number(this.ownStartForm.elements.startPp.value),
          reason: this.ownStartForm.elements.reason.value,
        }),
      });
      showToast("Startwert gespeichert.", "success");
      this.ownStartForm.elements.reason.value = "";
      this.renderOwnStart(view);
    } catch (error) {
      showToast(error.message, "error");
    } finally {
      button.disabled = false;
    }
  }

  async loadLevelHistory() {
    try {
      const history = await apiFetch(`/company/partners/${this.levelPartnerId}/career-level/history`);
      this.levelHistory.rows = history.map((entry) => ({
        date: formatInstantDate(entry.changedAt),
        change: entry.fromLevelName ? `${entry.fromLevelName} → ${entry.toLevelName}` : entry.toLevelName,
        cause: LEVEL_CAUSE_LABELS[entry.cause] ?? entry.cause,
        reason: entry.reason ?? "–",
        user: entry.changedBy,
      }));
    } catch (error) {
      this.levelHistory.error = error.message;
    }
  }

  async changeLevel(event) {
    event.preventDefault();
    const button = this.levelForm.querySelector("button[type='submit']");
    button.disabled = true;
    try {
      await apiFetch(`/company/partners/${this.levelPartnerId}/career-level`, {
        method: "PUT",
        body: JSON.stringify({
          levelId: Number(this.levelForm.elements.levelId.value),
          reason: this.levelForm.elements.reason.value,
        }),
      });
      showToast("Karrierestufe geändert.", "success");
      await this.load();
      const partner = this.partners.find((p) => p.id === this.levelPartnerId);
      this.querySelector("#level-current").textContent = `Aktuelle Stufe: ${partner?.careerLevelName ?? "–"}`;
      this.levelForm.elements.reason.value = "";
      await this.loadLevelHistory();
    } catch (error) {
      showToast(error.message, "error");
    } finally {
      button.disabled = false;
    }
  }

  async load() {
    try {
      // The shop overview is an add-on: if it fails, the partner list still loads and the
      // "Webshop" buttons show a neutral "Status unbekannt".
      const [partners, shops, levels] = await Promise.all([
        apiFetch("/company/partners"),
        apiFetch("/company/shops").catch(() => null),
        apiFetch("/company/career-levels").catch(() => []),
      ]);
      this.levels = levels;
      this.partners = partners;
      const shopStatusByPartner = new Map((shops ?? []).map((shop) => [shop.partnerId, shop.status]));
      const pendingByPartner = new Set((shops ?? []).filter((shop) => shop.pendingReview).map((shop) => shop.partnerId));
      this.renderReviewCounter(shops ? pendingByPartner.size : 0);
      // The overview has one entry per partner; a missing one means "not enabled".
      const shopStatusOf = (partnerId) => (shops ? shopStatusByPartner.get(partnerId) ?? "NOT_ENABLED" : null);
      // Selection only keeps partners that still exist after the reload.
      const known = new Set(this.partners.map((p) => p.id));
      for (const id of this.selectedPartnerIds) if (!known.has(id)) this.selectedPartnerIds.delete(id);
      this.renderSelection();
      this.table.rows = this.partners.map((p) => ({
        partnerId: p.id,
        shopEnablement: !shops ? "" : shopStatusOf(p.id) === "NOT_ENABLED" ? "not-enabled" : "enabled",
        partnerNumber: p.partnerNumber,
        name: p.name,
        firstName: p.firstName ?? "",
        lastName: p.lastName ?? "",
        careerLevel: p.careerLevelName ?? "–",
        activeLabel: p.active ? "active" : "inactive",
        statusBadge: `<status-badge status="${p.active ? "active" : "inactive"}"></status-badge>`,
        proofStatus: this.proofStatusLabel(p.tradeProof),
        actions: `<div class="row-actions">
          <button type="button" data-edit-id="${p.id}">Partnerdaten Bearbeiten</button>
          <button type="button" class="row-actions__secondary" data-proof-id="${p.id}">Nachweis</button>
          <button type="button" class="row-actions__secondary" data-training-id="${p.id}">Schulungen</button>
          <button type="button" class="row-actions__secondary" data-manage-id="${p.id}">Artikel</button>
          <button type="button" class="row-actions__secondary" data-logins-id="${p.id}">Logins</button>
          <button type="button" class="row-actions__secondary" data-level-id="${p.id}">Stufe &amp; Eigenrabatt</button>
          ${shopActionButton(p.id, shopStatusOf(p.id), pendingByPartner.has(p.id))}
        </div>`,
      }));
      const requestedPartnerId = new URLSearchParams(location.hash.split("?")[1] ?? "").get("enablement");
      if (requestedPartnerId) await this.openEnablement(requestedPartnerId);
    } catch (error) {
      this.table.error = error.message;
    }
  }

  async openProof(partnerId) {
    // New dialog session: clears the upload form and ignores responses for a previously opened
    // partner, so a file chosen for one partner can never be sent for another.
    this.proofDownloadController?.abort();
    this.proofDownloadController = undefined;
    this.proofSession = (this.proofSession ?? 0) + 1;
    this.proofPartnerId = partnerId;
    this.proofVersion = undefined;
    this.proofUploadForm.reset();
    const partner = this.partners?.find((p) => String(p.id) === String(partnerId));
    this.querySelector("#proof-partner").textContent = partner ? `Partner: ${partner.name} (${partner.partnerNumber})` : "";
    this.proofModal.open();
    await this.loadProof();
  }

  async loadProof() {
    const session = this.proofSession;
    this.proofStatus.textContent = "Nachweis wird geladen …";
    this.proofError.hidden = true;
    this.proofRetry.hidden = true;
    this.proofMetadata.hidden = true;
    this.proofMetadata.innerHTML = "";
    this.proofDownload.hidden = true;
    this.proofReviewForm.hidden = true;
    this.proofUploadDetails.hidden = true;
    try {
      const proof = await apiFetch(`/company/partners/${this.proofPartnerId}/trade-proof`);
      if (session !== this.proofSession) return;
      this.proofVersion = proof.present ? proof.version : "NONE";
      fillTradeRegisterIdentifier(this.proofUploadForm, proof.registerIdentifier, "proofRegister");
      this.querySelector("#proof-upload-submit").textContent = proof.present ? "Nachweis ersetzen" : "Nachweis hochladen";
      // With a proof present, replacing is the rare, destructive action: folded away behind a summary
      // and warned about (no history). Without one, uploading is the only action, so it is shown directly.
      this.querySelector("#proof-upload-summary").hidden = !proof.present;
      this.querySelector("#proof-upload-heading").hidden = proof.present;
      this.querySelector("#proof-upload-intro").textContent = proof.present
        ? "Ersetzt den aktuellen Nachweis endgültig. Der bisherige Nachweis ist danach nicht mehr verfügbar."
        : "Zum Beispiel, wenn der Nachweis per E-Mail eingegangen ist.";
      this.proofUploadDetails.open = !proof.present;
      this.proofUploadDetails.hidden = false;
      if (!proof.present) {
        this.proofStatus.textContent = "Für diesen Partner ist noch kein Nachweis hinterlegt.";
        return;
      }
      this.proofStatus.textContent = this.proofStatusLabel(proof);
      this.proofMetadata.innerHTML = "";
      for (const [label, value] of [
        ["Datei", proof.filename],
        ["Hochgeladen", `${formatInstantDate(proof.uploadedAt)} von ${proof.uploadedBy === "COMPANY" ? "der Firma" : "dem Partner"}`],
        ["Register", `${proof.registerIdentifier.country} / ${proof.registerIdentifier.type}`],
        ["Kennzeichen", proof.registerIdentifier.value],
      ]) {
        const term = document.createElement("dt");
        term.textContent = label;
        const description = document.createElement("dd");
        description.textContent = value ?? "–";
        this.proofMetadata.append(term, description);
      }
      this.proofMetadata.hidden = false;
      this.proofDownload.hidden = false;
      this.proofReviewForm.hidden = false;
      this.proofReviewForm.elements.version.value = proof.version;
      this.proofFilename = proof.filename;
      this.proofReviewForm.elements.status.value = proof.status === "REJECTED" ? "REJECTED" : "ACCEPTED";
      this.proofReviewForm.elements.rejectionReason.value = proof.rejectionReason ?? "";
      this.syncRejectionField();
    } catch (error) {
      if (session !== this.proofSession) return;
      this.proofStatus.textContent = "Nachweis konnte nicht geladen werden.";
      this.proofError.textContent = error.message;
      this.proofError.hidden = false;
      this.proofRetry.hidden = false;
    }
  }

  async openTraining(partnerId) {
    this.trainingSession = (this.trainingSession ?? 0) + 1;
    this.trainingPartnerId = partnerId;
    this.trainingForm.reset();
    this.ownershipForm.reset();
    this.ownershipForm.elements.since.max = todayIso();
    this.ownershipForm.elements.productId.innerHTML = "";
    this.ownershipList.innerHTML = "";
    this.ownershipStatus.textContent = "";
    // No data of the previously opened partner while the new one loads.
    this.trainingTable.rows = [];
    this.trainingEvents.innerHTML = "";
    this.trainingForm.elements.specialistAreaId.innerHTML = "";
    this.trainingForm.elements.trainedOn.max = todayIso();
    const partner = this.partners.find((p) => String(p.id) === String(partnerId));
    this.querySelector("#training-partner").textContent = partner ? `Partner: ${partner.name} (${partner.partnerNumber})` : "";
    this.trainingModal.open();
    await this.loadTraining();
  }

  async loadTraining() {
    // Only the newest load of the current session may render: an older, slower response would
    // otherwise bring back an event that was deleted in between.
    const load = this.trainingLoad = (this.trainingLoad ?? 0) + 1;
    const session = this.trainingSession;
    const current = () => session === this.trainingSession && load === this.trainingLoad;
    const areaSelect = this.trainingForm.elements.specialistAreaId;
    this.trainingStatus.textContent = "Schulungen werden geladen …";
    try {
      const [matrix, catalog] = await Promise.all([
        apiFetch(`/company/partners/${this.trainingPartnerId}/training`),
        apiFetch("/company/products").then((products) => ({ products }))
          .catch((error) => ({ products: [], error: error.message })),
      ]);
      if (!current()) return;
      this.trainingStatus.textContent = "";
      this.trainingTable.rows = matrix.areas.map((row) => ({
        area: `${row.code} – ${row.name}${row.active ? "" : " (deaktiviert)"}`,
        stateLabel: TRAINING_STATE_LABELS[row.state],
        lastBasic: row.lastBasicTraining ? formatDate(row.lastBasicTraining) : "–",
        lastRepetition: row.lastRepetition ? formatDate(row.lastRepetition) : "–",
        activeOwnerships: row.activeOwnerships,
        entitlementLabel: row.entitled ? "Ja" : row.missingCondition,
      }));
      // Read after the request so a draft changed while loading is preserved.
      const selectedArea = areaSelect.value;
      areaSelect.innerHTML = `<option value="">Bitte wählen</option>` + matrix.areas.filter((row) => row.active)
        .map((row) => `<option value="${row.areaId}">${escapeHtml(row.code)} – ${escapeHtml(row.name)}</option>`).join("");
      areaSelect.value = selectedArea;
      if (areaSelect.value !== selectedArea) areaSelect.value = "";
      this.trainingEvents.innerHTML = matrix.events.length === 0
        ? "<li>Noch keine Schulung eingetragen.</li>"
        : matrix.events.map((e) => `
          <li class="login-list__item">
            <span>${formatDate(e.trainedOn)} · ${escapeHtml(e.areaCode)} · ${e.kind === "GRUNDSCHULUNG" ? "Grundschulung" : "Wiederholung"}</span>
            <button type="button" class="button-danger" data-delete-training-id="${e.id}">Löschen</button>
          </li>`).join("");
      const productSelect = this.ownershipForm.elements.productId;
      const selection = productSelect.value;
      const activeAreas = new Set(matrix.areas.filter((area) => area.active).map((area) => area.areaId));
      const activeProducts = new Set(matrix.ownerships.filter((o) => !o.endedOn).map((o) => o.productId));
      this.ownershipStatus.textContent = catalog.error ? `Artikel konnten nicht geladen werden: ${catalog.error}` : "";
      productSelect.innerHTML = '<option value="">Bitte wählen</option>' + catalog.products
        .filter((p) => p.qualifiesOwnership && activeAreas.has(p.specialistAreaId) && !activeProducts.has(p.id))
        .map((p) => `<option value="${p.id}">${escapeHtml(p.articleNumber)} – ${escapeHtml(p.name)}</option>`).join("");
      productSelect.value = selection;
      if (productSelect.value !== selection) productSelect.value = "";
      this.ownershipList.innerHTML = matrix.ownerships.length ? matrix.ownerships.map((o) => `
        <li class="login-list__item">
          <div>
            <strong>${escapeHtml(o.articleNumber)} – ${escapeHtml(o.productName)}</strong>
            <div>${escapeHtml(o.areaCode)} · seit ${formatDate(o.since)} · ${o.endedOn ? "Beendet am " + formatDate(o.endedOn) : o.reviewRequired ? "Prüfung erforderlich" : "Aktiv"}</div>
            <div>Belegreferenz: <code>${escapeHtml(o.proofReference)}</code></div>
            ${o.reviewRequired ? "<div>Nach erneuter Prüfung diesen Eintrag beenden und neu erfassen.</div>" : ""}
          </div>
          ${o.endedOn ? "" : `<form data-end-ownership-id="${o.id}">
            <label>Ende <input type="date" name="endedOn" min="${o.since}" max="${todayIso()}" value="${todayIso()}" required /></label>
            <button type="submit" class="button-danger">Beenden</button>
          </form>`}
        </li>`).join("") : "<li>Noch kein Warenbesitz eingetragen.</li>";
    } catch (error) {
      if (!current()) return;
      this.trainingTable.rows = [];
      this.trainingEvents.innerHTML = "";
      areaSelect.innerHTML = "";
      this.ownershipForm.elements.productId.innerHTML = "";
      this.ownershipList.innerHTML = "";
      this.trainingStatus.textContent = `Schulungen konnten nicht geladen werden: ${error.message}`;
    }
  }

  async recordOwnership(event) {
    event.preventDefault();
    const session = this.trainingSession;
    if (this.trainingPending === session) return;
    this.trainingPending = session;
    const elements = this.ownershipForm.elements;
    try {
      await apiFetch(`/company/partners/${this.trainingPartnerId}/training/ownerships`, {
        method: "POST",
        body: JSON.stringify({
          productId: Number(elements.productId.value),
          since: elements.since.value,
          proofReference: elements.proofReference.value,
        }),
      });
      if (session !== this.trainingSession) return;
      this.ownershipForm.reset();
      showToast("Warenbesitz eingetragen.", "success");
      await this.loadTraining();
    } catch (error) {
      if (session === this.trainingSession) showToast(error.message, "error");
    } finally {
      if (this.trainingPending === session) this.trainingPending = undefined;
    }
  }

  async endOwnership(event) {
    event.preventDefault();
    const session = this.trainingSession;
    if (this.trainingPending === session) return;
    const form = event.target;
    this.trainingPending = session;
    try {
      await apiFetch(`/company/partners/${this.trainingPartnerId}/training/ownerships/${form.dataset.endOwnershipId}/end`, {
        method: "PUT",
        body: JSON.stringify({ endedOn: form.elements.endedOn.value }),
      });
      if (session !== this.trainingSession) return;
      showToast("Warenbesitz beendet.", "success");
      await this.loadTraining();
    } catch (error) {
      if (session === this.trainingSession) showToast(error.message, "error");
    } finally {
      if (this.trainingPending === session) this.trainingPending = undefined;
    }
  }

  async recordTraining(event) {
    event.preventDefault();
    const session = this.trainingSession;
    if (this.trainingPending === session) return;
    this.trainingPending = session;
    const elements = this.trainingForm.elements;
    try {
      await apiFetch(`/company/partners/${this.trainingPartnerId}/training/events`, {
        method: "POST",
        body: JSON.stringify({
          specialistAreaId: Number(elements.specialistAreaId.value),
          kind: elements.kind.value,
          trainedOn: elements.trainedOn.value,
        }),
      });
      if (session !== this.trainingSession) return;
      showToast("Schulung eingetragen.", "success");
      elements.trainedOn.value = "";
      await this.loadTraining();
    } catch (error) {
      if (session === this.trainingSession) showToast(error.message, "error");
    } finally {
      if (this.trainingPending === session) this.trainingPending = undefined;
    }
  }

  async deleteTraining(button) {
    const session = this.trainingSession;
    button.disabled = true;
    try {
      await apiFetch(`/company/partners/${this.trainingPartnerId}/training/events/${button.dataset.deleteTrainingId}`,
        { method: "DELETE" });
      if (session !== this.trainingSession) return;
      showToast("Schulung gelöscht.", "success");
      await this.loadTraining();
    } catch (error) {
      if (session !== this.trainingSession) return;
      showToast(error.message, "error");
      button.disabled = false;
    }
  }

  syncRejectionField() {
    this.proofRejectionField.hidden = this.proofReviewForm.elements.status.value !== "REJECTED";
  }

  async downloadProof() {
    if (this.proofDownloadController) return;
    const session = this.proofSession;
    const controller = this.proofDownloadController = new AbortController();
    try {
      // Pinned to the loaded version: a replaced proof is rejected (409) instead of
      // downloading bytes that differ from the version under review.
      const version = encodeURIComponent(this.proofReviewForm.elements.version.value);
      await apiDownload(`/company/partners/${this.proofPartnerId}/trade-proof/download?version=${version}`,
        this.proofFilename, { signal: controller.signal });
    } catch (error) {
      if (session !== this.proofSession || error.name === "AbortError") return;
      this.proofError.textContent = error.message;
      this.proofError.hidden = false;
    } finally {
      if (this.proofDownloadController === controller) this.proofDownloadController = undefined;
    }
  }

  async uploadProof(event) {
    event.preventDefault();
    const session = this.proofSession;
    if (this.proofUploading === session || !this.proofVersion) return;
    const partnerId = this.proofPartnerId;
    const file = this.proofUploadForm.elements.proofFile.files[0];
    if (!file) return;
    const identifier = readTradeRegisterIdentifier(this.proofUploadForm, "proofRegister");
    const formData = new FormData();
    formData.append("expectedVersion", this.proofVersion);
    formData.append("registerCountry", identifier.country);
    formData.append("registerType", identifier.type);
    formData.append("registerValue", identifier.value);
    formData.append("file", file);
    this.proofUploading = session;
    try {
      await apiFetchForm(`/company/partners/${partnerId}/trade-proof`, formData);
      showToast("Nachweis hochgeladen. Bitte jetzt prüfen.", "success");
      if (session === this.proofSession) {
        this.proofUploadForm.reset();
        await this.loadProof();
      }
      await this.load();
    } catch (error) {
      if (session !== this.proofSession) return;
      this.proofError.textContent = error.message;
      this.proofError.hidden = false;
    } finally {
      if (this.proofUploading === session) this.proofUploading = undefined;
    }
  }

  async reviewProof(event) {
    event.preventDefault();
    const session = this.proofSession;
    if (this.proofReviewing === session) return;
    this.proofReviewing = session;
    const formData = new FormData(this.proofReviewForm);
    try {
      await apiFetch(`/company/partners/${this.proofPartnerId}/trade-proof/review`, {
        method: "PUT",
        body: JSON.stringify({
          version: formData.get("version"),
          status: formData.get("status"),
          rejectionReason: formData.get("status") === "REJECTED" ? formData.get("rejectionReason") || null : null,
        }),
      });
      showToast("Prüfung gespeichert.", "success");
      if (session === this.proofSession) this.proofModal.close();
      await this.load();
    } catch (error) {
      if (session !== this.proofSession) return;
      this.proofError.textContent = error.message;
      this.proofError.hidden = false;
    } finally {
      if (this.proofReviewing === session) this.proofReviewing = undefined;
    }
  }

  async openShop(partnerId) {
    // A new dialog session: responses still in flight for a previously opened partner
    // are ignored (shopAction), so they can never fill or act on this partner's dialog.
    this.shopSession = (this.shopSession ?? 0) + 1;
    this.shopBusy = false;
    this.shopPartnerId = partnerId;
    this.shop = null;
    const partner = this.partners?.find((p) => String(p.id) === String(partnerId));
    this.querySelector("#shop-partner-name").textContent = partner?.name ?? "Webshop";
    this.querySelector("#shop-badge").innerHTML = "";
    this.querySelector("#shop-loading").hidden = false;
    for (const id of ["#shop-hint", "#shop-details", "#shop-reason", "#shop-enable-section", "#shop-release-section",
      "#shop-kennung-section", "#shop-history-section"]) {
      this.querySelector(id).hidden = true;
    }
    this.shopModal.open();
    await this.shopAction(() => apiFetch(`/company/partners/${partnerId}/shop`));
  }

  // Runs one shop request for the current dialog session, then re-renders the dialog or
  // shows the German error inline. One request at a time per session (double-submit guard).
  async shopAction(request, successMessage) {
    if (this.shopBusy) return;
    const session = this.shopSession;
    this.shopBusy = true;
    const error = this.querySelector("#shop-error");
    error.hidden = true;
    try {
      const shop = await request();
      if (successMessage) {
        showToast(successMessage, "success");
        this.load();
      }
      if (session === this.shopSession) this.renderShop(shop);
    } catch (requestError) {
      if (session === this.shopSession) {
        error.textContent = requestError.message;
        error.hidden = false;
      }
    } finally {
      if (session === this.shopSession) this.shopBusy = false;
    }
  }

  renderShop(shop) {
    this.shop = shop;
    this.querySelector("#shop-loading").hidden = true;
    renderShopStatus(this.shopModal, shop);
    this.renderEnablement(shop);
    const enabled = shop.status !== "NOT_ENABLED";
    if (!enabled) {
      // Not enabled: only the enablement; no link, release or identifier management yet.
      for (const id of ["#shop-details", "#shop-reason", "#shop-release-section", "#shop-kennung-section"]) {
        this.querySelector(id).hidden = true;
      }
      this.renderShopHistory(shop);
      return;
    }

    // Release only by approving a submission (shop-change-review): the dialog leads to the review.
    const reviewState = this.querySelector("#shop-review-state");
    const reviewLink = this.querySelector("#shop-review-link");
    if (shop.submission) {
      reviewState.textContent = `${REVIEW_KIND[shop.submission.fullReview]} wartet auf Prüfung – ${submittedText(shop.submission)}.`;
      reviewLink.href = `#/company/shop-review?id=${encodeURIComponent(shop.submission.id)}`;
      reviewLink.hidden = false;
    } else {
      reviewState.textContent = shop.status === "NOT_RELEASED"
        ? "Noch nichts zur Prüfung eingereicht."
        : shop.status === "OFFLINE_COMPANY"
          ? "Der Shop geht erst wieder online, wenn der Partner ihn erneut einreicht und Sie ihn freigeben."
          : "Keine offene Einreichung.";
      reviewLink.hidden = true;
    }
    this.querySelector("#shop-takedown-open").hidden = !shop.releasedAt || shop.status === "OFFLINE_COMPANY"
      || shop.status === "IN_REVIEW";
    this.shopTakedownForm.hidden = true;
    this.shopTakedownForm.reset();
    this.querySelector("#shop-release-section").hidden = false;
    this.renderLegalHint(shop);

    this.shopKennungForm.elements.kennung.value = shop.kennung;
    this.querySelector("#shop-kennung-warning").hidden = true;
    this.querySelector("#shop-kennung-section").hidden = false;
    this.renderShopHistory(shop);
  }

  // Review audit log of the shop (shop-change-review "Review audit log"), newest first.
  async renderShopHistory(shop) {
    const section = this.querySelector("#shop-history-section");
    const list = this.querySelector("#shop-history");
    const session = this.shopSession;
    if (!shop.enabledAt && !shop.revokedAt) {
      section.hidden = true;
      return;
    }
    try {
      const events = await apiFetch(`/company/partners/${this.shopPartnerId}/shop/history`);
      if (session !== this.shopSession) return;
      list.innerHTML = events.length
        ? events.map((event) => `<li>
            <span class="shop-history__what">${escapeHtml(eventLabel(event.type))}</span>
            <span class="shop-history__when">${escapeHtml(formatDateTime(event.createdAt))} · ${escapeHtml(event.actor)}</span>
            ${event.reason ? `<span class="shop-history__reason">${escapeHtml(event.reason)}</span>` : ""}
          </li>`).join("")
        : `<li class="shop-history__empty">Noch keine Einreichung.</li>`;
      section.hidden = false;
    } catch {
      if (session === this.shopSession) section.hidden = true;
    }
  }

  // "N offene Shop-Prüfungen" above the table (shop-change-review "Review queue and counters").
  renderReviewCounter(count) {
    const counter = this.querySelector("#shop-review-counter");
    counter.hidden = count === 0;
    this.querySelector("#shop-review-counter-link").textContent = count === 1
      ? "1 offene Shop-Prüfung" : `${count} offene Shop-Prüfungen`;
  }

  // "Freischaltung": confirm the suggested identifier and enable, or revoke with confirmation.
  renderEnablement(shop) {
    const enabled = shop.status !== "NOT_ENABLED";
    const info = this.querySelector("#shop-enable-info");
    const by = (name) => (name ? ` von ${name}` : "");
    if (enabled) {
      info.textContent = shop.enabledAt
        ? `Freigeschaltet am ${formatInstantDate(shop.enabledAt)}${by(shop.enabledBy)}.`
        : "Freigeschaltet.";
    } else {
      info.textContent = shop.revokedAt
        ? `Freischaltung am ${formatInstantDate(shop.revokedAt)}${by(shop.revokedBy)} zurückgenommen. Alle Shop-Daten sind erhalten; nach erneuter Freischaltung muss der Shop wieder freigegeben werden.`
        : "";
    }
    info.hidden = !info.textContent;
    this.shopEnableForm.hidden = enabled;
    this.querySelector("#shop-enable-kennung-hint").hidden = enabled;
    if (!enabled) this.shopEnableForm.elements.kennung.value = shop.kennung ?? "";
    this.querySelector("#shop-revoke-open").hidden = !enabled;
    this.querySelector("#shop-revoke-confirm").hidden = true;
    this.querySelector("#shop-enable-section").hidden = false;
  }

  enableShop(event) {
    event.preventDefault();
    const kennung = this.shopEnableForm.elements.kennung.value.trim();
    this.shopAction(() => apiFetch(`/company/partners/${this.shopPartnerId}/shop/enable`, {
      method: "POST",
      body: JSON.stringify({ kennung }),
    }), "Webshop freigeschaltet.");
  }

  revokeShop() {
    this.shopAction(() => apiFetch(`/company/partners/${this.shopPartnerId}/shop/revoke`, { method: "POST" }),
      "Freischaltung zurückgenommen.");
  }

  renderSelection() {
    const count = this.selectedPartnerIds.size;
    this.querySelector("#selection-count").textContent = count === 0
      ? "Keine Partner ausgewählt"
      : count === 1 ? "1 Partner ausgewählt" : `${count} Partner ausgewählt`;
    this.querySelector("#clear-selection").hidden = count === 0;
    this.querySelector("#bulk-enable-shop").disabled = count === 0;
  }

  openBulkEnable() {
    const count = this.selectedPartnerIds.size;
    if (count === 0) return;
    this.querySelector("#shop-bulk-question").textContent =
      `${count === 1 ? "Einem Partner" : `${count} Partnern`} den Webshop freischalten?`;
    this.querySelector("#shop-bulk-note").hidden = false;
    this.querySelector("#shop-bulk-result").hidden = true;
    this.querySelector("#shop-bulk-error").hidden = true;
    const confirm = this.querySelector("#shop-bulk-confirm");
    confirm.hidden = false;
    confirm.disabled = false;
    this.querySelector("#shop-bulk-cancel").textContent = "Abbrechen";
    this.shopBulkModal.open();
  }

  async bulkEnableShops() {
    const confirm = this.querySelector("#shop-bulk-confirm");
    if (confirm.disabled) return;
    confirm.disabled = true;
    const error = this.querySelector("#shop-bulk-error");
    error.hidden = true;
    try {
      const result = await apiFetch("/company/shops/enable", {
        method: "POST",
        body: JSON.stringify({ partnerIds: [...this.selectedPartnerIds] }),
      });
      this.renderBulkResult(result);
      confirm.hidden = true;
      this.querySelector("#shop-bulk-cancel").textContent = "Schließen";
      this.selectedPartnerIds.clear();
      this.renderSelection();
      this.load();
    } catch (requestError) {
      error.textContent = requestError.message;
      error.hidden = false;
      confirm.disabled = false;
    }
  }

  renderBulkResult(result) {
    const enabled = result.enabled.length;
    const lines = [`<p><strong>${enabled === 1 ? "1 Webshop" : `${enabled} Webshops`} freigeschaltet.</strong></p>`];
    if (result.skipped.length) {
      lines.push(`<p>Übersprungen:</p><ul class="shop-bulk__skipped">${result.skipped
        .map((entry) => `<li>${escapeHtml(entry.name ?? `Partner ${entry.partnerId}`)}: ${escapeHtml(entry.reason)}</li>`)
        .join("")}</ul>`);
    }
    const box = this.querySelector("#shop-bulk-result");
    box.innerHTML = lines.join("");
    box.hidden = false;
    this.querySelector("#shop-bulk-question").textContent = "Ergebnis";
    this.querySelector("#shop-bulk-note").hidden = true;
  }

  // Release gate (shop-legal spec): production refuses approval while legal texts are missing;
  // staging releases with marked placeholders, which the dialog says plainly.
  renderLegalHint(shop) {
    const hint = this.querySelector("#shop-legal-hint");
    const missing = shop.missingLegalTexts ?? 0;
    hint.hidden = missing === 0;
    if (!missing) return;
    const count = missing === 1 ? "1 Rechtstext fehlt" : `${missing} Rechtstexte fehlen`;
    hint.innerHTML = shop.legalGate
      ? `${count} im <a href="#/company/profile">Firmenprofil</a>. Erst danach lässt sich der Shop freigeben.`
      : `${count} im <a href="#/company/profile">Firmenprofil</a>. Der Shop zeigt dafür markierte Platzhalter; auf dieser Testumgebung ist die Freigabe trotzdem möglich.`;
  }

  changeShopKennung(event) {
    event.preventDefault();
    const kennung = this.shopKennungForm.elements.kennung.value.trim();
    this.shopAction(() => apiFetch(`/company/partners/${this.shopPartnerId}/shop/kennung`, {
      method: "PUT",
      body: JSON.stringify({ kennung }),
    }), "Kennung gespeichert.");
  }

  takeShopOffline(event) {
    event.preventDefault();
    const reason = this.shopTakedownForm.elements.reason.value.trim();
    this.shopAction(() => apiFetch(`/company/partners/${this.shopPartnerId}/shop/takedown`, {
      method: "POST",
      body: JSON.stringify({ reason }),
    }), "Webshop offline genommen.");
  }

  proofStatusLabel(proof) {
    if (!proof?.present) return "Fehlt";
    return { PENDING: "Ausstehend", ACCEPTED: "Akzeptiert", REJECTED: "Abgelehnt" }[proof.status] ?? "Unbekannt";
  }

  openCreate() {
    this.form.reset();
    fillTaxIdentifier(this.form, null);
    this.form.elements.id.value = "";
    // New partners always start at the lowest level (career-levels spec).
    this.renderLevelOptions(this.form.elements.careerLevelId, this.levels?.[0]?.id);
    this.form.elements.careerLevelId.disabled = true;
    this.querySelector("#career-level-hint").textContent =
      "Neue Partner starten auf der niedrigsten Stufe. Danach ändern Sie die Stufe über „Stufe & Eigenrabatt“, mit Grund.";
    this.partnerNumberHint.hidden = true;
    this.formSteps.start(0);
    this.modal.setAttribute("title", "Neuer Partner");
    this.modal.open();
  }

  openEdit(id) {
    const partner = this.partners.find((p) => String(p.id) === String(id));
    if (!partner) return;
    this.form.elements.id.value = partner.id;
    this.form.elements.partnerNumber.value = partner.partnerNumber;
    const el = this.form.elements;
    el.salutation.value = partner.salutation ?? "";
    el.titlePrefix.value = partner.titlePrefix ?? "";
    el.firstName.value = partner.firstName ?? "";
    el.lastName.value = partner.lastName ?? "";
    el.titleSuffix.value = partner.titleSuffix ?? "";
    el.companyName.value = partner.companyName ?? "";
    fillAddress(this.form, "address", partner.address);
    fillTaxIdentifier(this.form, partner.taxIdentifier);
    this.form.elements.email.value = partner.email ?? "";
    this.form.elements.phone.value = partner.phone ?? "";
    this.form.elements.internalNote.value = partner.internalNote ?? "";
    this.form.elements.active.checked = partner.active;
    this.partnerNumberHint.hidden = false;

    this.renderLevelOptions(this.form.elements.careerLevelId, partner.careerLevelId);
    this.form.elements.careerLevelId.disabled = true;
    this.querySelector("#career-level-hint").textContent = "Die Stufe ändern Sie in der Partnerliste über „Stufe & Eigenrabatt“, mit Grund.";
    this.formSteps.start(-1);

    this.modal.setAttribute("title", "Partner bearbeiten");
    this.modal.open();
  }

  // Login bindings (bind-partner-login-to-oidc-subject): separate from the partner form.
  async openLogins(partnerId) {
    this.loginsPartnerId = partnerId;
    this.loginForm.reset();
    this.loginList.innerHTML = "<li>Lade Logins…</li>";
    this.loginsModal.open();
    await this.loadLogins();
  }

  async loadLogins() {
    const partnerId = this.loginsPartnerId;
    try {
      const logins = await apiFetch(`/company/partners/${partnerId}/logins`);
      // Ignore a late response for a dialog that was meanwhile opened for another partner.
      if (partnerId !== this.loginsPartnerId) return;
      this.activeLogins = logins.filter((l) => !l.revokedAt).length;
      this.loginList.innerHTML = logins.length === 0
        ? "<li>Noch kein Login verknüpft.</li>"
        : logins.map((l) => `
          <li class="login-list__item${l.revokedAt ? " login-list__item--revoked" : ""}">
            <strong>${l.personName ? escapeHtml(l.personName) : "Gemeinsamer Login"}</strong>
            <code>${escapeHtml(l.oidcSubject)}</code>
            <span>${l.revokedAt ? `entfernt am ${formatDate(l.revokedAt.slice(0, 10))}` : `seit ${formatDate(l.createdAt.slice(0, 10))}`}</span>
            ${l.revokedAt ? "" : `<button type="button" class="row-actions__secondary" data-rename-login-id="${l.id}">Name ändern</button>
              <button type="button" class="button-danger" data-revoke-login-id="${l.id}">Entfernen</button>
              <div data-rename-box hidden><form class="entity-form entity-form--inline" data-rename-form="${l.id}">
                <form-field label="Name der Person (leer = gemeinsamer Login)" name="personName"><input name="personName" maxlength="120"
                  autocomplete="off" value="${escapeHtml(l.personName ?? "")}" /></form-field>
                <div class="entity-form__actions"><button type="submit">Speichern</button></div>
              </form></div>`}
          </li>`).join("");
    } catch (error) {
      if (partnerId !== this.loginsPartnerId) return;
      this.loginList.innerHTML = "<li>Logins konnten nicht geladen werden.</li>";
      showToast(error.message, "error");
    }
  }

  async addLogin(event) {
    event.preventDefault();
    if (this.loginPending) return;
    this.loginPending = true;
    const submit = this.loginForm.querySelector("button[type=submit]");
    submit.disabled = true;
    try {
      await apiFetch(`/company/partners/${this.loginsPartnerId}/logins`, {
        method: "POST",
        body: JSON.stringify({
          oidcSubject: this.loginForm.elements.oidcSubject.value,
          personName: this.loginForm.elements.personName.value,
        }),
      });
      showToast("Login verknüpft.", "success");
      this.loginForm.reset();
      await this.loadLogins();
    } catch (error) {
      showToast(error.message, "error");
    } finally {
      this.loginPending = false;
      submit.disabled = false;
    }
  }

  async renameLogin(form) {
    const button = form.querySelector("button[type=submit]");
    if (button.disabled) return;
    button.disabled = true;
    try {
      await apiFetch(`/company/partners/${this.loginsPartnerId}/logins/${form.dataset.renameForm}`, {
        method: "PUT",
        body: JSON.stringify({ personName: form.elements.personName.value }),
      });
      showToast("Name gespeichert.", "success");
      await this.loadLogins();
    } catch (error) {
      showToast(error.message, "error");
      if (error.status === 409 || error.status === 404) await this.loadLogins();
    } finally {
      button.disabled = false;
    }
  }

  async revokeLogin(button) {
    if (this.activeLogins === 1
      && !window.confirm("Das ist der letzte aktive Login dieses Partners. Danach kann sich dort niemand mehr anmelden. Trotzdem entfernen?")) return;
    button.disabled = true;
    try {
      await apiFetch(`/company/partners/${this.loginsPartnerId}/logins/${button.dataset.revokeLoginId}`, { method: "DELETE" });
      showToast("Login entfernt.", "success");
    } catch (error) {
      showToast(error.message, "error");
    }
    await this.loadLogins();
  }

  async openEnablement(partnerId) {
    const partner = this.partners.find((p) => String(p.id) === String(partnerId));
    if (!partner) return;
    this.enablementPartnerId = partnerId;
    this.enablementModal.setAttribute("title", `Artikel freischalten – ${partner.name}`);
    this.enablementModal.open();
    await this.loadEnablement();
  }

  async loadEnablement() {
    try {
      const products = await apiFetch(`/company/partners/${this.enablementPartnerId}/products`);
      this.enablementTable.rows = products.map((p) => ({
        name: p.name,
        priceLabel: priceStackHtml(p.price, p.netPrice),
        category: p.category ?? "–",
        enabledCheckbox: `<input type="checkbox" data-toggle-product-id="${p.productId}" ${p.enabled ? "checked" : ""} />`,
      }));
    } catch (error) {
      showToast(error.message, "error");
    }
  }

  async toggleEnablement(productId, enabled) {
    try {
      await apiFetch(`/company/partners/${this.enablementPartnerId}/products/${productId}`, {
        method: enabled ? "PUT" : "DELETE",
      });
      showToast(enabled ? "Artikel freigeschaltet." : "Artikel gesperrt.", "success");
    } catch (error) {
      showToast(error.message, "error");
      await this.loadEnablement();
    }
  }

  async handleSubmit(event) {
    event.preventDefault();
    if (this.submitting) return;
    this.submitting = true;
    const data = new FormData(this.form);
    const id = data.get("id");

    const payload = {
      partnerNumber: data.get("partnerNumber"),
      salutation: data.get("salutation") || null,
      titlePrefix: data.get("titlePrefix") || null,
      firstName: data.get("firstName"),
      lastName: data.get("lastName"),
      titleSuffix: data.get("titleSuffix") || null,
      companyName: data.get("companyName") || null,
      address: readAddress(this.form, "address"),
      taxIdentifier: readTaxIdentifier(this.form),
      email: data.get("email") || null,
      phone: data.get("phone") || null,
      internalNote: data.get("internalNote"),
      active: this.form.elements.active.checked,
    };

    try {
      if (id) {
        await apiFetch(`/company/partners/${id}`, { method: "PUT", body: JSON.stringify(payload) });
        showToast("Partner aktualisiert.", "success");
      } else {
        await apiFetch("/company/partners", { method: "POST", body: JSON.stringify(payload) });
        showToast("Partner angelegt.", "success");
      }
      this.modal.close();
      this.load();
    } catch (error) {
      showToast(error.message, "error");
    } finally {
      this.submitting = false;
    }
  }
}

customElements.define("company-partner-list-page", CompanyPartnerListPage);
