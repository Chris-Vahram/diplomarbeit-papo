// "Endkunden" of the company (company-customer-management spec): all end customers of the own
// partners with search, filters and a detail overlay. The company corrects portal customers with
// the shared <customer-dialog>; shop customers and expired customers stay read-only. No create,
// delete or reassignment (deviation A-11).
import { apiFetch, apiDownload } from "../lib/api.js";
import { showToast } from "../components/toast-notice.js";
import { escapeHtml } from "../lib/html.js";
import {
  formatDate, formatEuro, customerName, customerContactLine, countryName, SALUTATION_LABELS,
} from "../lib/format.js";
import { nameWithOriginHtml, originFilter, ORIGIN_LABELS } from "../lib/origin.js";
import { doiBadgeHtml, doiStatusLabel, formatInstantDate, DOI_SORT_RANK } from "../lib/doi.js";

const LANGUAGES = { DE: "Deutsch", EN: "Englisch" };
const CHANGE_ROLES = { COMPANY: "Firma", PARTNER: "Partner" };

function canEdit(kunde) {
  // Own customers "Eigenbedarf" come from the partner data (company-customer-management).
  return kunde.origin !== "SHOP" && kunde.origin !== "SELF" && kunde.doiStatus !== "ABGELAUFEN";
}

function partnerLabel(row) {
  return row.partnerActive ? row.partnerName : `${row.partnerName} (inaktiv)`;
}

function addressHtml(address) {
  if (!address) return "–";
  return [address.street, `${address.postalCode} ${address.city}`, countryName(address.country)]
    .map(escapeHtml).join("<br>");
}

function dl(entries) {
  return `<dl class="profile-readonly">${entries
    .map(([label, value]) => `<dt>${label}</dt><dd>${value}</dd>`).join("")}</dl>`;
}

function lastChangeText(kunde) {
  return kunde.lastChangedAt
    ? `Zuletzt geändert von ${CHANGE_ROLES[kunde.lastChangedByRole] ?? "–"} am ${formatInstantDate(kunde.lastChangedAt)}`
    : "keine Angabe";
}

function detailHtml(detail) {
  const k = detail.customer;
  const auth = detail.authorization;
  const doi = k.origin === "SELF"
    ? [["Bestätigung", "Eigenbedarf des Partners, kein Double-Opt-in; Änderungen in den Partnerdaten"]]
    : k.origin === "SHOP"
    ? [["Bestätigung", "Shop-Endkunde, kein Double-Opt-in"]]
    : [
        ["Bestätigung", escapeHtml(doiStatusLabel(k)) || "–"],
        ["Frist", k.doiDeadline ? formatInstantDate(k.doiDeadline) : "–"],
        ["Bestätigt am", k.doiConfirmedAt ? formatInstantDate(k.doiConfirmedAt) : "–"],
        ["Reminder gesendet", k.doiReminderSentAt ? formatInstantDate(k.doiReminderSentAt) : "–"],
      ];
  const orders = detail.orders.length
    ? `<table class="data-table__table"><thead><tr><th>Datum</th><th>Bestellnummer</th><th>Status</th><th>Wert brutto</th></tr></thead><tbody>${
      detail.orders.map((o) => `<tr><td>${formatDate(o.orderDate)}</td><td>${o.id}</td>
        <td><status-badge status="${o.status.toLowerCase()}"></status-badge></td><td>${formatEuro(o.orderValue)}</td></tr>`).join("")
    }</tbody></table>`
    : "<p>Noch keine Bestellung.</p>";
  return `
    <section class="customer-details">
      ${dl([
        ["Name", escapeHtml(customerName(k))],
        ...(customerContactLine(k) ? [["Kontakt", escapeHtml(customerContactLine(k))]] : []),
        ["Kundentyp", k.customerType === "FIRMA" ? "Firma" : "Privat"],
        ["Anrede", escapeHtml(SALUTATION_LABELS[k.salutation] ?? "–")],
        ["E-Mail", escapeHtml(k.email ?? "–")],
        ["Telefon", escapeHtml(k.phone ?? "–")],
        ["Sprache", LANGUAGES[k.language] ?? "–"],
        ["Rechnungsadresse", addressHtml(k.address)],
        ["Lieferadresse", k.deliveryAddress ? addressHtml(k.deliveryAddress) : "wie Rechnungsadresse"],
        ["Herkunft", ORIGIN_LABELS[k.origin] ?? "Portal"],
        ["Angelegt am", k.createdAt ? formatInstantDate(k.createdAt) : "vor Einführung erfasst"],
        ["Partner", `${escapeHtml(detail.partnerName)} (${escapeHtml(detail.partnerNumber)})${detail.partnerActive ? "" : " – inaktiv"}`],
        ...doi,
        ...(k.doiLegacy ? [["Hinweis", "Bestand vor DOI"]] : []),
        ["Ermächtigung", auth
          ? `${formatInstantDate(auth.confirmedAt)}<br>Texte: Ermächtigung ${escapeHtml(auth.authorizationTextVersion)}, Datenschutz ${escapeHtml(auth.privacyVersion)}, Widerruf ${escapeHtml(auth.withdrawalVersion)}, AGB ${escapeHtml(auth.termsVersion)}`
          : "keine Ermächtigung erfasst"],
        ["Letzte Änderung", escapeHtml(lastChangeText(k))],
      ])}
      <h3>Bestellungen</h3>
      ${orders}
      ${canEdit(k) ? `<div class="entity-form__actions"><button type="button" class="button-primary" data-edit-id="${k.id}">Bearbeiten</button></div>` : ""}
    </section>`;
}

class CompanyCustomerListPage extends HTMLElement {
  connectedCallback() {
    this.classList.add("area--company");
    this.innerHTML = `
      <div class="list-header">
        <h1>Endkunden</h1>
        <button type="button" class="button-secondary" id="export-customers-btn" aria-describedby="export-hint" disabled>Export (Excel)</button>
      </div>
      <p id="export-hint">Der Export umfasst alle bestätigten Portal-Endkunden, die zu Ihrer Suche und Ihren Filtern passen.</p>
      <data-table id="company-customer-table"></data-table>
      <modal-dialog id="customer-details" title="Endkunde"><div id="customer-details-content"></div></modal-dialog>
      <customer-dialog id="customer-dialog" endpoint="/company/customers"></customer-dialog>
    `;
    this.table = this.querySelector("#company-customer-table");
    this.exportButton = this.querySelector("#export-customers-btn");
    this.exportButton.addEventListener("click", () => this.exportCustomers());
    this.table.columns = [
      { key: "nameCell", label: "Name", html: true, mobile: "title", sortKey: "name" },
      { key: "partnerLabel", label: "Partner", sortKey: "partnerLabel" },
      { key: "doiCell", label: "Bestätigung", html: true, sortKey: "doiRank" },
      { key: "city", label: "Ort" },
      { key: "createdLabel", label: "Angelegt am", sortKey: "createdAt" },
      { key: "lastOrderLabel", label: "Letzte Bestellung", mobile: "meta", sortKey: "lastOrderDate" },
      { key: "actions", label: "", html: true },
    ];
    this.table.emptyMessage = "Ihre Partner haben noch keine Endkunden.";
    this.table.retry = () => this.load();
    this.table.searchKeys = ["name", "searchNames", "email", "city"];
    this.table.pageSize = 20;
    this.table.rowKey = "id";

    this.detailsModal = this.querySelector("#customer-details");
    this.detailsContent = this.querySelector("#customer-details-content");
    this.dialog = this.querySelector("#customer-dialog");

    this.table.addEventListener("row-click", (event) => this.openDetails(event.detail.id));
    this.addEventListener("click", (event) => {
      const edit = event.target.closest("[data-edit-id]");
      if (edit) this.openEdit(edit.dataset.editId, edit);
    });
    this.addEventListener("customer-saved", ({ detail }) => {
      showToast(detail.emailChanged
        ? "Endkunde aktualisiert. Eine neue Bestätigungs-E-Mail wurde gesendet."
        : "Endkunde aktualisiert.", "success");
      this.load();
    });

    this.load();
  }

  updateExportButton() {
    this.exportButton.disabled = !this.listReady || this.exporting;
  }

  async exportCustomers() {
    if (!this.listReady || this.exporting) return;
    const customerIds = this.table.filteredRows
      .filter((row) => row.origin === "PORTAL" && row.doiStatus === "BESTAETIGT")
      .map((row) => row.id);
    this.exporting = true;
    this.updateExportButton();
    try {
      await apiDownload("/company/customers/export", "PAPO-Endkunden.xlsx", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ customerIds }),
      });
    } catch (error) {
      showToast(error.message, "error");
    } finally {
      this.exporting = false;
      this.updateExportButton();
    }
  }

  async load() {
    const load = this.loadVersion = (this.loadVersion ?? 0) + 1;
    this.listReady = false;
    this.updateExportButton();
    try {
      const rows = await apiFetch("/company/customers");
      if (load !== this.loadVersion) return;
      this.rows = rows;
    } catch (error) {
      if (load === this.loadVersion) this.table.error = error.message;
      return;
    }
    if (!this.isConnected) return;
    // Set on every load so a newly added partner appears in the partner filter.
    this.table.filters = [
      { key: "partnerId", type: "select", label: "Partner", options: this.partnerOptions() },
      {
        key: "doiStatus",
        type: "select",
        label: "Bestätigung",
        options: [
          { value: "OFFEN", label: "Wartet auf Bestätigung" },
          { value: "BESTAETIGT", label: "Bestätigt" },
          { value: "ABGELAUFEN", label: "Abgelaufen" },
          { value: "NONE", label: "Ohne DOI (Shop)" },
        ],
      },
      originFilter("PORTAL", { withOwn: true }),
    ];
    this.table.rows = this.rows
      .map((row) => {
        const k = row.customer;
        return {
          id: k.id,
          name: customerName(k),
          searchNames: [k.companyName, k.firstName, k.lastName].filter(Boolean).join(" "),
          email: k.email ?? "",
          city: k.address?.city ?? "",
          nameCell: nameWithOriginHtml(customerName(k), k.origin),
          origin: k.origin,
          partnerId: String(row.partnerId),
          partnerLabel: partnerLabel(row),
          doiCell: doiBadgeHtml(k),
          doiStatus: k.doiStatus ?? "NONE",
          doiRank: DOI_SORT_RANK[k.doiStatus] ?? null,
          createdAt: k.createdAt ?? "",
          createdLabel: k.createdAt ? formatInstantDate(k.createdAt) : "–",
          lastOrderDate: k.lastOrderDate,
          lastOrderLabel: k.lastOrderDate ? formatDate(k.lastOrderDate) : "Noch keine Bestellung",
          actions: canEdit(k) ? `<div class="row-actions"><button type="button" data-edit-id="${k.id}">Bearbeiten</button></div>` : "",
        };
      })
      .sort((a, b) => a.name.localeCompare(b.name, "de-AT"));
    this.listReady = true;
    this.updateExportButton();
  }

  // Distinct partners of the loaded customers, keyed by id.
  partnerOptions() {
    const byId = new Map(this.rows.map((row) => [String(row.partnerId), partnerLabel(row)]));
    return [...byId.entries()]
      .map(([value, label]) => ({ value, label }))
      .sort((a, b) => a.label.localeCompare(b.label, "de-AT"));
  }

  async openDetails(id) {
    let detail;
    try {
      detail = await apiFetch(`/company/customers/${id}`);
    } catch (error) {
      showToast(error.message, "error");
      return;
    }
    this.detailsModal.setAttribute("title", customerName(detail.customer));
    this.detailsContent.innerHTML = detailHtml(detail);
    this.detailsModal.open();
  }

  openEdit(id, opener) {
    const row = this.rows?.find((r) => String(r.customer.id) === String(id));
    if (!row) return;
    this.detailsModal.close();
    // From the detail overlay focus returns to the table, the overlay is closed by then.
    this.dialog.openEdit(row.customer, opener.closest("#customer-details") ? this.table : opener, partnerLabel(row));
  }
}

customElements.define("company-customer-list-page", CompanyCustomerListPage);
