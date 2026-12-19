import { apiFetch } from "../lib/api.js";
import { showToast } from "../components/toast-notice.js";
import { formatAddress, formatDate, customerName } from "../lib/format.js";
import { nameWithOriginHtml, originFilter } from "../lib/origin.js";
import { doiBadgeHtml, DOI_SORT_RANK } from "../lib/doi.js";
import { escapeHtml } from "../lib/html.js";
import { isOwnCustomer, ownDataMissingHtml } from "../lib/own-order.js";

// Decided (Chris, 2026-07-13): 60 days for now, revisit with the client at the
// next Termin (design.md, decision 5).
const DORMANT_THRESHOLD_DAYS = 60;

// Whole-calendar-day diff, not elapsed milliseconds - avoids boundary
// misclassification across timezones/DST (design.md, decision 5b).
function daysSinceLastOrder(isoDate) {
  const [year, month, day] = isoDate.split("-").map(Number);
  const then = Date.UTC(year, month - 1, day);
  const now = new Date();
  const today = Date.UTC(now.getFullYear(), now.getMonth(), now.getDate());
  return Math.round((today - then) / 86400000);
}

function isDormant(lastOrderDate) {
  if (!lastOrderDate) return true;
  return daysSinceLastOrder(lastOrderDate) > DORMANT_THRESHOLD_DAYS;
}

// No edit for expired Endkunden; the one reminder only while it is still possible. Deleting
// only without orders (the server checks it again). An empty <span> keeps the first action slot,
// so "Löschen" stays in its column (fixed action grid in base.css).
function actionsHtml(kunde) {
  // Own customer "Eigenbedarf": mirrored from the partner data, never edited or deleted here.
  if (isOwnCustomer(kunde)) {
    return `<div class="row-actions"><a class="button-primary" href="#/partner/orders/new?kunde=${kunde.id}">Für mich bestellen</a></div>`;
  }
  const main = kunde.doiStatus === "ABGELAUFEN"
    ? kunde.reminderPossibleUntil ? `<button type="button" data-reminder-id="${kunde.id}">Reminder senden</button>` : "<span></span>"
    : `<button type="button" data-edit-id="${kunde.id}">Bearbeiten</button>`;
  const remove = kunde.lastOrderDate
    ? ""
    : `<button type="button" class="button-ghost row-actions__delete" data-delete-id="${kunde.id}">Löschen</button>`;
  return `<div class="row-actions">${main}${remove}</div>`;
}

// At most two lines in the table (constant row height); the full text stays as tooltip.
function clampHtml(html, fullText) {
  return `<span class="cell-clamp" title="${escapeHtml(fullText)}">${html}</span>`;
}

class PartnerCustomerListPage extends HTMLElement {
  connectedCallback() {
    this.classList.add("area--partner");
    this.innerHTML = `
      <div class="list-header">
        <h1>Meine Endkunden</h1>
        <button type="button" class="button-primary" id="new-customer-btn">Neuer Endkunde</button>
      </div>
      <data-table id="customer-table"></data-table>
      <customer-dialog id="customer-dialog"></customer-dialog>
      <modal-dialog id="delete-modal" title="Endkunde löschen">
        <p>Soll <strong data-delete-name></strong> endgültig gelöscht werden? Die Daten können nicht wiederhergestellt werden.</p>
        <div class="entity-form__actions">
          <button type="button" class="button-secondary" data-delete-cancel>Abbrechen</button>
          <button type="button" class="button-danger" data-delete-confirm>Endgültig löschen</button>
        </div>
      </modal-dialog>
      <div class="customer-create-status" id="customer-create-status" role="status" hidden>
        <p id="customer-create-status-message"></p>
        <button type="button" data-customer-retry-list hidden>Liste erneut laden</button>
        <button type="button" data-customer-resume hidden>Eingabe fortsetzen</button>
      </div>
    `;

    this.table = this.querySelector("#customer-table");
    this.table.columns = [
      { key: "nameCell", label: "Name", html: true, mobile: "title", sortKey: "name" },
      { key: "doiCell", label: "Bestätigung", html: true, sortKey: "doiRank" },
      { key: "addressCell", label: "Adresse", html: true, sortKey: "addressSort" },
      { key: "lastOrderCell", label: "Letzte Bestellung", html: true, mobile: "meta", sortKey: "lastOrderDate" },
      { key: "actions", label: "", html: true },
    ];
    this.table.filters = [
      {
        key: "aktivitaet",
        type: "select",
        label: "Aktivität",
        keepPinned: true,
        options: [
          { value: "inaktiv", label: "Länger keine Bestellung" },
          { value: "aktiv", label: "Kürzlich bestellt" },
        ],
      },
      originFilter("PORTAL", { withOwn: true }),
      {
        key: "doiStatus",
        type: "select",
        label: "Bestätigung",
        options: [
          { value: "OFFEN", label: "Wartet auf Bestätigung" },
          { value: "BESTAETIGT", label: "Bestätigt" },
          { value: "ABGELAUFEN", label: "Abgelaufen" },
        ],
      },
    ];
    this.table.emptyMessage = "Noch keine Endkunden angelegt.";
    this.table.retry = () => this.load();
    // Company, first and last name, so a company customer is also found by its contact person.
    this.table.searchKeys = ["name", "searchNames"];
    this.table.pageSize = 20;

    this.createButton = this.querySelector("#new-customer-btn");
    this.dialog = this.querySelector("#customer-dialog");
    this.createStatus = this.querySelector("#customer-create-status");
    this.createStatusMessage = this.querySelector("#customer-create-status-message");
    this.retryListButton = this.querySelector("[data-customer-retry-list]");
    this.resumeButton = this.querySelector("[data-customer-resume]");
    this.createdCustomerId = null;
    this.refreshPending = false;
    this.reminderPending = false;
    this.loadGeneration = 0;
    this.createButton.addEventListener("click", () => {
      if (this.refreshPending) return;
      this.hideStatus();
      this.dialog.openCreate(this.createButton);
    });
    this.table.addEventListener("click", (event) => {
      const edit = event.target.closest("[data-edit-id]");
      if (edit) this.openEditDialog(edit);
      const reminder = event.target.closest("[data-reminder-id]");
      if (reminder) this.sendReminder(reminder);
      const remove = event.target.closest("[data-delete-id]");
      if (remove) this.askDelete(remove);
    });
    this.deleteModal = this.querySelector("#delete-modal");
    this.deleteConfirm = this.querySelector("[data-delete-confirm]");
    this.querySelector("[data-delete-cancel]").addEventListener("click", () => this.deleteModal.close());
    this.deleteConfirm.addEventListener("click", () => this.deleteCustomer());
    this.deleteModal.addEventListener("modal-close", () => this.deleteOpener?.isConnected && this.deleteOpener.focus());
    this.addEventListener("customer-saved", (event) => this.onSaved(event.detail));
    this.addEventListener("customer-create-unclear", () =>
      this.showStatus("Speicherstatus unklar. Bitte zuerst die Endkundenliste prüfen.", { resume: true }));
    this.addEventListener("customer-check-list", () => {
      this.showStatus("Speicherstatus unklar. Bitte zuerst die Endkundenliste prüfen.", { resume: true });
      this.load();
    });
    this.retryListButton.addEventListener("click", () => this.load(this.createdCustomerId));
    this.resumeButton.addEventListener("click", () => this.dialog.resume());

    this.load();
  }

  openEditDialog(button) {
    if (this.refreshPending) return;
    const kunde = this.kunden?.find((k) => String(k.id) === button.dataset.editId);
    if (!kunde) return;
    this.hideStatus();
    this.dialog.openEdit(kunde, button);
  }

  onSaved({ customer, created, emailChanged }) {
    if (!created) {
      showToast(emailChanged
        ? "Endkunde aktualisiert. Eine neue Bestätigungs-E-Mail wurde gesendet."
        : "Endkunde aktualisiert.", "success");
      this.load();
      return;
    }
    showToast("Endkunde angelegt. Bestellung erst nach Bestätigung der E-Mail möglich.", "success");
    this.createdCustomerId = customer.id;
    this.refreshPending = true;
    this.createButton.disabled = true;
    this.load(customer.id);
  }

  askDelete(button) {
    const kunde = this.kunden?.find((k) => String(k.id) === button.dataset.deleteId);
    if (!kunde) return;
    this.deleteId = kunde.id;
    this.deleteOpener = button;
    this.querySelector("[data-delete-name]").textContent = customerName(kunde);
    this.deleteModal.open();
    this.querySelector("[data-delete-cancel]").focus();
  }

  async deleteCustomer() {
    if (this.deleteConfirm.disabled) return;
    this.deleteConfirm.disabled = true;
    try {
      await apiFetch(`/partner/customers/${this.deleteId}`, { method: "DELETE" });
      this.deleteOpener = null;
      this.deleteModal.close();
      showToast("Endkunde gelöscht.", "success");
      this.load();
    } catch (error) {
      showToast(error.message, "error");
    } finally {
      this.deleteConfirm.disabled = false;
    }
  }

  // One reminder per expired Endkunde (customer-double-opt-in spec).
  async sendReminder(button) {
    if (this.reminderPending) return;
    this.reminderPending = true;
    button.disabled = true;
    try {
      await apiFetch(`/partner/customers/${button.dataset.reminderId}/reminder`, { method: "POST" });
      showToast("Reminder gesendet. Der neue Link ist 7 Tage gültig.", "success");
      this.load();
    } catch (error) {
      button.disabled = false;
      showToast(error.message, "error");
    } finally {
      this.reminderPending = false;
    }
  }

  showStatus(message, { retry = false, resume = false } = {}) {
    this.createStatus.hidden = false;
    this.createStatusMessage.textContent = message;
    this.retryListButton.hidden = !retry;
    this.resumeButton.hidden = !resume;
  }

  hideStatus() {
    this.createStatus.hidden = true;
  }

  async load(createdCustomerId = null) {
    const generation = ++this.loadGeneration;
    try {
      const kunden = await apiFetch("/partner/customers");
      if (!this.isConnected || generation !== this.loadGeneration) return;
      this.kunden = kunden;
      const rows = kunden
        .map((k) => {
          const own = isOwnCustomer(k);
          // The dormancy marker does not apply to the own customer (customer-management).
          const dormant = !own && isDormant(k.lastOrderDate);
          const dateText = k.lastOrderDate ? formatDate(k.lastOrderDate) : "Noch keine Bestellung";
          // Without any order "Noch keine Bestellung" says enough; the filter still counts it.
          const badge = dormant && k.lastOrderDate ? ` <span class="dormant-badge">Inaktiv</span>` : "";
          return {
            id: k.id,
            name: customerName(k),
            searchNames: [k.companyName, k.firstName, k.lastName].filter(Boolean).join(" "),
            nameCell: clampHtml(nameWithOriginHtml(customerName(k), k.origin)
              + (k.customerType === "FIRMA" ? ` <span class="origin-badge" title="Firmenkunde">Firma</span>` : ""),
              customerName(k)),
            origin: k.origin,
            _pinned: own,
            doiCell: own ? ownDataMissingHtml(k) : doiBadgeHtml(k),
            doiStatus: k.doiStatus ?? "",
            doiRank: DOI_SORT_RANK[k.doiStatus] ?? null,
            addressLabel: k.address ? formatAddress(k.address) : "–",
            addressCell: clampHtml(escapeHtml(k.address ? formatAddress(k.address) : "–"), k.address ? formatAddress(k.address) : ""),
            addressSort: k.address ? formatAddress(k.address) : "",
            lastOrderCell: `${dateText}${badge}`,
            lastOrderDate: k.lastOrderDate,
            aktivitaet: dormant ? "inaktiv" : "aktiv",
            actions: actionsHtml(k),
          };
        })
        // Oldest-first default: never-ordered (null) Endkunden first, then oldest
        // to newest last order (design.md, decision 6).
        .sort((a, b) => {
          if (a._pinned !== b._pinned) return a._pinned ? -1 : 1;
          if (createdCustomerId && a.id === createdCustomerId) return -1;
          if (createdCustomerId && b.id === createdCustomerId) return 1;
          if (!a.lastOrderDate) return b.lastOrderDate ? -1 : 0;
          if (!b.lastOrderDate) return 1;
          return a.lastOrderDate < b.lastOrderDate ? -1 : a.lastOrderDate > b.lastOrderDate ? 1 : 0;
        });
      this.table.rows = rows;
      if (createdCustomerId) {
        this.table.querySelector("[data-table-reset]")?.click();
        this.createdCustomerId = null;
        this.refreshPending = false;
        this.createButton.disabled = false;
        this.hideStatus();
      }
    } catch (error) {
      if (!this.isConnected || generation !== this.loadGeneration) return;
      if (createdCustomerId) {
        this.showStatus("Endkunde angelegt. Liste konnte nicht aktualisiert werden.", { retry: true });
        return;
      }
      this.table.error = error.message;
    }
  }
}

customElements.define("partner-customer-list-page", PartnerCustomerListPage);
