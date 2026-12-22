// "Einschulungen" of the company (customer-instruction spec, design B0): cases from local test
// orders with filters and a detail overlay to assign, close and correct. Local pilot only.
import { apiDownload, apiFetch } from "../lib/api.js";
import { showToast } from "../components/toast-notice.js";
import { escapeHtml } from "../lib/html.js";
import { formatAddress, formatDate, formatDateTime } from "../lib/format.js";
import {
  INSTRUCTION_STATUS, instructionStatus, instructionStatusHtml, proofEntries,
} from "../lib/instruction-status.js";

function dl(entries) {
  return `<dl class="profile-readonly">${entries
    .map(([label, value]) => `<dt>${label}</dt><dd>${value}</dd>`).join("")}</dl>`;
}

function eventHtml(event) {
  return `${formatDateTime(event.at)}, ${escapeHtml(event.by)}${event.reason ? `<br>Grund: ${escapeHtml(event.reason)}` : ""}`;
}

function historyHtml(history) {
  if (!history.length) return "<p>Noch keine Zuteilung.</p>";
  return `<ul>${history.map((entry) => `<li><strong>${escapeHtml(entry.partnerName)}</strong>,
    ${formatDateTime(entry.assignedAt)}, ${entry.assignedBy ? escapeHtml(entry.assignedBy) : "automatisch"}${
    entry.reason ? `<br>Grund: ${escapeHtml(entry.reason)}` : ""}${
    entry.acceptedAt ? `<br>Angenommen: ${formatDateTime(entry.acceptedAt)}` : ""}${
    entry.appointmentOn ? `, Termin: ${formatDate(entry.appointmentOn)}` : ""}</li>`).join("")}</ul>`;
}

function formHtml(action, title, hint, fields, button) {
  return `
    <h3>${title}</h3>
    ${hint ? `<p class="form-hint">${hint}</p>` : ""}
    <form class="entity-form" data-action="${action}">
      ${fields}
      <div class="entity-form__actions"><button type="submit">${button}</button></div>
    </form>`;
}

function reasonField(required) {
  return `<form-field class="form-field--wide" label="Grund${required ? "" : " (optional)"}" name="reason" ${required ? "required" : ""}>
    <textarea name="reason" minlength="3" maxlength="500" rows="2"></textarea></form-field>`;
}

function actionsHtml({ row, candidates, result, correction }) {
  if (result) {
    return correction ? "" : formHtml("correction", "Ergebnis korrigieren",
      "Das ursprüngliche Ergebnis bleibt sichtbar. Eine Korrektur ist nur einmal möglich.",
      reasonField(true), "Korrektur speichern");
  }
  if (!candidates.length) {
    return formHtml("closure", "Ohne berechtigte Person abschließen",
      "Derzeit ist kein Partner für diesen Fachbereich einschulungsberechtigt. Der Abschluss beendet die Suche.",
      reasonField(true), "Fall abschließen");
  }
  const others = candidates.filter((candidate) => candidate.id !== row.assignedPartnerId);
  if (!others.length) {
    return `<p class="form-hint">Kein weiterer Partner ist für diesen Fachbereich einschulungsberechtigt.</p>`;
  }
  const hint = row.assignedPartnerId && others.length === candidates.length
    ? "Der zugeteilte Partner ist derzeit nicht einschulungsberechtigt." : "";
  const title = row.assignedPartnerId ? "Partner ersetzen" : "Partner zuteilen";
  const options = others.map((candidate) => `<option value="${candidate.id}">${escapeHtml(candidate.name)}
    (${escapeHtml(candidate.partnerNumber)}), offene Fälle: ${candidate.openCases}</option>`).join("");
  return formHtml("assignment", title, hint,
    `<form-field class="form-field--wide" label="Berechtigter Partner" name="partnerId" required>
      <select name="partnerId"><option value="">Bitte wählen</option>${options}</select></form-field>${reasonField(false)}`,
    title);
}

function detailHtml(detail) {
  const { row } = detail;
  const article = row.articleName
    ? `${escapeHtml(row.articleName)}${detail.articleNumber ? ` (${escapeHtml(detail.articleNumber)})` : ""}` : "–";
  return `
    ${dl([
      ["Status", instructionStatusHtml(row)],
      ["Bestellung", `Nr. ${row.orderId}`],
      ["Artikel", article],
      ["Fachbereich", escapeHtml(row.areaName)],
      ["Endkunde", escapeHtml(detail.customerName ?? "–")],
      ["Lieferadresse", escapeHtml(formatAddress(detail.deliveryAddress) || "–")],
      ["Verkäufer", escapeHtml(row.sellerName)],
      ["Zugeteilt an", escapeHtml(row.assignedPartnerName ?? "Noch niemand")],
      ["Angelegt am", formatDateTime(row.createdAt)],
      ...proofEntries(detail.proof),
      ...(detail.result ? [["Ergebnis", eventHtml(detail.result)]] : []),
      ...(detail.correction ? [["Korrektur", eventHtml(detail.correction)]] : []),
    ])}
    <h3>Zuteilungsverlauf</h3>
    ${historyHtml(detail.history)}
    ${actionsHtml(detail)}`;
}

const SUCCESS = {
  assignment: "Partner zugeteilt.",
  closure: "Fall abgeschlossen.",
  correction: "Korrektur gespeichert.",
};

class CompanyInstructionListPage extends HTMLElement {
  connectedCallback() {
    this.classList.add("area--company");
    this.innerHTML = `
      <div class="list-header"><h1>Einschulungen</h1></div>
      <p class="form-hint">Lokaler Testbetrieb: Die Liste zeigt nur Fälle aus Testbestellungen.</p>
      <data-table id="instruction-table"></data-table>
      <modal-dialog id="instruction-details" title="Einschulung"><div id="instruction-content"></div></modal-dialog>
    `;
    this.table = this.querySelector("#instruction-table");
    this.table.columns = [
      { key: "orderCell", label: "Bestellung", html: true, sortKey: "orderId", mobile: "meta" },
      { key: "article", label: "Artikel", sortKey: "article", mobile: "title" },
      { key: "areaName", label: "Fachbereich", sortKey: "areaName" },
      { key: "sellerName", label: "Verkäufer", sortKey: "sellerName" },
      { key: "assignedLabel", label: "Zugeteilt an", sortKey: "assignedLabel" },
      { key: "statusCell", label: "Status", html: true, mobile: "status" },
      { key: "createdLabel", label: "Angelegt am", sortKey: "createdAt" },
    ];
    this.table.emptyMessage = "Noch keine Einschulungsfälle.";
    this.table.retry = () => this.load();
    this.table.searchKeys = ["orderLabel", "article", "sellerName", "assignedLabel"];
    this.table.pageSize = 20;
    this.table.rowKey = "id";
    this.modal = this.querySelector("#instruction-details");
    this.content = this.querySelector("#instruction-content");
    this.table.addEventListener("row-click", (event) => this.openDetails(event.detail.id));
    this.table.addEventListener("click", (event) => {
      const button = event.target.closest("[data-open-id]");
      if (button) this.openDetails(button.dataset.openId);
    });
    this.modal.addEventListener("modal-close", () => {
      this.detail = null;
      this.dropDetailRequest();
    });
    this.content.addEventListener("submit", (event) => this.submit(event));
    this.content.addEventListener("click", (event) => {
      if (event.target.closest("[data-proof]")) this.downloadProof();
    });
    this.load();
  }

  async load() {
    const load = this.loadVersion = (this.loadVersion ?? 0) + 1;
    let rows;
    try {
      rows = await apiFetch("/company/instructions");
    } catch (error) {
      if (load === this.loadVersion) this.table.error = error.message;
      return;
    }
    if (load !== this.loadVersion || !this.isConnected) return;
    this.updateFilters(rows);
    this.table.rows = rows.map((row) => ({
      id: row.id,
      orderId: row.orderId,
      orderLabel: `Nr. ${row.orderId}`,
      orderCell: `<button type="button" class="button-link" data-open-id="${row.id}">Nr. ${row.orderId}</button>`,
      article: row.articleName ?? "–",
      areaId: String(row.areaId),
      areaName: row.areaName,
      sellerName: row.sellerName,
      assignedLabel: row.assignedPartnerName ?? "–",
      shownStatus: instructionStatus(row),
      statusCell: instructionStatusHtml(row),
      createdAt: row.createdAt,
      createdLabel: formatDateTime(row.createdAt),
    }));
  }

  // Setting filters clears the chosen values, so only when the options changed. "Zugeteilt an" is a
  // text filter: its options would change with every assignment.
  updateFilters(rows) {
    const areas = [...new Map(rows.map((row) => [String(row.areaId), row.areaName]))]
      .map(([value, label]) => ({ value, label })).sort((a, b) => a.label.localeCompare(b.label, "de-AT"));
    const filters = [
      { key: "shownStatus", type: "select", label: "Status",
        options: Object.entries(INSTRUCTION_STATUS).map(([value, [label]]) => ({ value, label })) },
      { key: "areaId", type: "select", label: "Fachbereich", options: areas },
      { key: "assignedLabel", type: "text", label: "Zugeteilt an" },
    ];
    const signature = JSON.stringify(filters);
    if (signature === this.filterSignature) return;
    this.filterSignature = signature;
    this.table.filters = filters;
  }

  // A pending detail response must not reopen a closed dialog or replace a newer state.
  dropDetailRequest() {
    this.detailRequest = (this.detailRequest ?? 0) + 1;
  }

  async openDetails(id) {
    const request = this.detailRequest = (this.detailRequest ?? 0) + 1;
    try {
      const detail = await apiFetch(`/company/instructions/${id}`);
      if (request !== this.detailRequest || !this.isConnected) return;
      this.show(detail);
      this.modal.open();
    } catch (error) {
      if (request === this.detailRequest) showToast(error.message, "error");
    }
  }

  show(detail) {
    this.detail = detail;
    this.modal.setAttribute("title", `Einschulung zu Bestellung Nr. ${detail.row.orderId}`);
    this.content.innerHTML = detailHtml(detail);
  }

  async downloadProof() {
    const shown = this.detail;
    try {
      await apiDownload(`/company/instructions/${shown.row.id}/proof`, shown.proof.filename);
    } catch (error) {
      showToast(error.message, "error");
    }
  }

  async submit(event) {
    event.preventDefault();
    const form = event.target;
    const { action } = form.dataset;
    const shown = this.detail;
    if (!shown || this.saving) return;
    const button = form.querySelector("button[type='submit']");
    this.saving = true;
    this.dropDetailRequest();
    button.disabled = true;
    const body = { revision: shown.revision, reason: form.elements.reason.value };
    if (action === "assignment") body.partnerId = Number(form.elements.partnerId.value);
    try {
      const detail = await apiFetch(`/company/instructions/${shown.row.id}/${action}`, {
        method: action === "assignment" ? "PUT" : "POST",
        body: JSON.stringify(body),
      });
      showToast(SUCCESS[action], "success");
      if (this.detail === shown) this.show(detail);
      this.load();
    } catch (error) {
      showToast(error.message, "error");
      // Rejected by a rule (stale case, lost eligibility): show the current state instead.
      if ([400, 404, 409].includes(error.status)) {
        if (this.detail === shown) this.openDetails(shown.row.id);
        this.load();
      }
    } finally {
      this.saving = false;
      button.disabled = false;
    }
  }
}

customElements.define("company-instruction-list-page", CompanyInstructionListPage);
