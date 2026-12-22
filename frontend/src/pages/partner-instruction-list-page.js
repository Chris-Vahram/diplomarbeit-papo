// "Meine Einschulungen" of the partner (customer-instruction spec, design C0): cases currently assigned
// to the own company, with acceptance, appointment and confirmation. Local pilot only.
import { apiDownload, apiFetch, apiFetchForm } from "../lib/api.js";
import { showToast } from "../components/toast-notice.js";
import { escapeHtml } from "../lib/html.js";
import { formatAddress, formatDate, formatDateTime } from "../lib/format.js";
import {
  INSTRUCTION_STATUS, instructionStatus, instructionStatusHtml, proofEntries,
} from "../lib/instruction-status.js";

const MAX_PROOF_BYTES = 10 * 1024 * 1024;

// Calendar day in Austria as "YYYY-MM-DD", for date inputs.
function viennaDay(date) {
  return new Intl.DateTimeFormat("sv-SE", { timeZone: "Europe/Vienna" }).format(date);
}

function dl(entries) {
  return `<dl class="profile-readonly">${entries
    .map(([label, value]) => `<dt>${label}</dt><dd>${value}</dd>`).join("")}</dl>`;
}

function acceptanceForm(row) {
  const title = row.acceptedAt ? "Termin" : "Einschulung annehmen";
  return `
    <h3>${title}</h3>
    ${row.acceptedAt ? "" : `<p class="form-hint">Nach der Annahme sehen Sie die Telefonnummer des Endkunden. Wenn Sie die
      Einschulung nicht übernehmen können, wenden Sie sich bitte an die Firma.</p>`}
    <form class="entity-form" data-action="acceptance">
      <form-field label="Termin (optional)" name="appointmentOn">
        <input type="date" name="appointmentOn" min="${viennaDay(new Date())}" value="${row.appointmentOn ?? ""}" /></form-field>
      <div class="entity-form__actions"><button type="submit">${row.acceptedAt ? "Termin speichern" : "Annehmen"}</button></div>
    </form>`;
}

// personName is the person of the own login; without it (shared login) the name is typed.
function confirmationForm(row, personName) {
  return `
    <h3>Durchführung bestätigen</h3>
    <p class="form-hint">Bemerkung und Papierformular werden dem Endkunden per E-Mail geschickt.</p>
    <form class="entity-form" data-action="confirmation">
      <form-field class="form-field--wide" label="Nachweis" name="proofType" required>
        <select name="proofType">
          <option value="ONLINE">Onlineformular</option>
          <option value="PAPER">Papierformular hochladen</option>
        </select></form-field>
      ${personName
        ? `<p class="form-field--wide">Durchgeführt von: <strong>${escapeHtml(personName)}</strong><br>
            <span class="form-hint">Der Name kommt aus Ihrem persönlichen Login. Jede Person bestätigt ihre eigenen Einschulungen.</span></p>`
        : `<form-field class="form-field--wide" label="Durchgeführt von (Vor- und Nachname)" name="performedBy" required>
            <input name="performedBy" maxlength="120" autocomplete="name" /></form-field>`}
      <form-field label="Durchgeführt am" name="performedOn" required>
        <input type="date" name="performedOn" min="${viennaDay(new Date(row.createdAt))}" max="${viennaDay(new Date())}" /></form-field>
      <form-field class="form-field--wide" label="Bemerkung (optional)" name="note">
        <textarea name="note" maxlength="1000" rows="3"></textarea></form-field>
      <div data-file-field hidden><form-field class="form-field--wide" label="Datei (PDF, JPEG oder PNG; maximal 10 MiB) *" name="file">
        <input type="file" name="file" accept="application/pdf,.pdf,image/jpeg,.jpg,.jpeg,image/png,.png" /></form-field></div>
      <label class="checkbox-field"><input type="checkbox" name="confirmed" value="true" required />
        ${personName ? "Ich bestätige, dass ich die Einschulung beim Endkunden durchgeführt habe."
          : "Ich bestätige, dass die Einschulung beim Endkunden durchgeführt wurde."}</label>
      <div class="entity-form__actions"><button type="submit">Durchführung bestätigen</button></div>
    </form>`;
}

function detailHtml(detail) {
  const { row } = detail;
  const article = row.articleName
    ? `${escapeHtml(row.articleName)}${detail.articleNumber ? ` (${escapeHtml(detail.articleNumber)})` : ""}` : "–";
  const open = row.status === "ZUGETEILT";
  return `
    ${dl([
      ["Status", instructionStatusHtml(row)],
      ["Bestellung", `Nr. ${row.orderId}`],
      ["Artikel", article],
      ["Fachbereich", escapeHtml(row.areaName)],
      ["Endkunde", escapeHtml(detail.customerName ?? "–")],
      ["Lieferadresse", escapeHtml(formatAddress(detail.deliveryAddress) || "–")],
      ...(row.acceptedAt ? [["Telefon", escapeHtml(detail.customerPhone ?? "–")]] : []),
      ...(row.acceptedAt ? [["Angenommen am", formatDateTime(row.acceptedAt)]] : []),
      ...(row.appointmentOn ? [["Termin", formatDate(row.appointmentOn)]] : []),
      ...proofEntries(detail.proof),
      ...(detail.confirmedAt ? [["Bestätigt am", formatDateTime(detail.confirmedAt)]] : []),
    ])}
    ${open ? acceptanceForm(row) : ""}
    ${open && row.acceptedAt ? confirmationForm(row, detail.loginPersonName) : ""}`;
}

class PartnerInstructionListPage extends HTMLElement {
  connectedCallback() {
    this.classList.add("area--partner");
    this.innerHTML = `
      <div class="list-header"><h1>Meine Einschulungen</h1></div>
      <p class="form-hint">Lokaler Testbetrieb: Die Liste zeigt nur Fälle aus Testbestellungen.</p>
      <data-table id="instruction-table"></data-table>
      <modal-dialog id="instruction-details" title="Einschulung" confirm-discard><div id="instruction-content"></div></modal-dialog>
    `;
    this.table = this.querySelector("#instruction-table");
    this.table.columns = [
      { key: "orderCell", label: "Bestellung", html: true, sortKey: "orderId", mobile: "meta" },
      { key: "article", label: "Artikel", sortKey: "article", mobile: "title" },
      { key: "areaName", label: "Fachbereich", sortKey: "areaName" },
      { key: "statusCell", label: "Status", html: true, mobile: "status" },
      { key: "appointmentLabel", label: "Termin", sortKey: "appointmentOn" },
      { key: "createdLabel", label: "Angelegt am", sortKey: "createdAt" },
    ];
    this.table.filters = [{ key: "shownStatus", type: "select", label: "Status",
      options: ["ZUGETEILT", "ANGENOMMEN", "TERMINIERT", "NACHWEIS_VORHANDEN"]
        .map((value) => ({ value, label: INSTRUCTION_STATUS[value][0] })) }];
    this.table.emptyMessage = "Ihnen sind derzeit keine Einschulungen zugeteilt.";
    this.table.retry = () => this.load();
    this.table.searchKeys = ["orderLabel", "article", "areaName"];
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
    this.content.addEventListener("change", (event) => {
      if (event.target.name === "proofType") this.syncFileField(event.target.form);
    });
    this.content.addEventListener("click", (event) => {
      if (event.target.closest("[data-proof]")) this.downloadProof();
    });
    this.load();
  }

  syncFileField(form) {
    const paper = form.elements.proofType.value === "PAPER";
    form.querySelector("[data-file-field]").hidden = !paper;
    form.elements.file.required = paper;
    if (!paper) form.elements.file.value = "";
  }

  async load() {
    const load = this.loadVersion = (this.loadVersion ?? 0) + 1;
    let rows;
    try {
      rows = await apiFetch("/partner/instructions");
    } catch (error) {
      if (load === this.loadVersion) this.table.error = error.message;
      return;
    }
    if (load !== this.loadVersion || !this.isConnected) return;
    this.table.rows = rows.map((row) => ({
      id: row.id,
      orderId: row.orderId,
      orderLabel: `Nr. ${row.orderId}`,
      orderCell: `<button type="button" class="button-link" data-open-id="${row.id}">Nr. ${row.orderId}</button>`,
      article: row.articleName ?? "–",
      areaName: row.areaName,
      shownStatus: instructionStatus(row),
      statusCell: instructionStatusHtml(row),
      appointmentOn: row.appointmentOn ?? "",
      appointmentLabel: row.appointmentOn ? formatDate(row.appointmentOn) : "–",
      createdAt: row.createdAt,
      createdLabel: formatDateTime(row.createdAt),
    }));
  }

  // A pending detail response must not reopen a closed dialog or replace a newer state.
  dropDetailRequest() {
    this.detailRequest = (this.detailRequest ?? 0) + 1;
  }

  async openDetails(id) {
    const request = this.detailRequest = (this.detailRequest ?? 0) + 1;
    try {
      const detail = await apiFetch(`/partner/instructions/${id}`);
      if (request !== this.detailRequest || !this.isConnected) return;
      this.show(detail);
      this.modal.open();
    } catch (error) {
      if (request !== this.detailRequest) return;
      showToast(error.message, "error");
      if (error.status === 404) this.modal.close(); // reassigned meanwhile
    }
  }

  // Saving an appointment or a conflict redraws the dialog: a started confirmation of the same case is
  // carried over, otherwise the dialog has no unsaved entries any more.
  show(detail) {
    const old = this.detail?.row.id === detail.row.id
      ? this.content.querySelector("form[data-action='confirmation']")?.elements : null;
    const samePerson = this.detail?.loginPersonName === detail.loginPersonName;
    this.detail = detail;
    this.modal.setAttribute("title", `Einschulung zu Bestellung Nr. ${detail.row.orderId}`);
    this.content.innerHTML = detailHtml(detail);
    const form = this.content.querySelector("form[data-action='confirmation']");
    // The name field exists only for a shared login and can come or go with a change of the own login.
    const texts = ["performedBy", "performedOn", "note"].filter((name) => old?.[name]);
    if (!form || !old || !(texts.some((name) => old[name].value) || old.confirmed.checked || old.file.files.length)) {
      this.modal.markClean();
      return;
    }
    for (const name of ["proofType", ...texts]) if (form.elements[name]) form.elements[name].value = old[name].value;
    // Another person or wording must be confirmed anew.
    form.elements.confirmed.checked = old.confirmed.checked && samePerson;
    form.elements.file.files = old.file.files;
    this.syncFileField(form);
  }

  async downloadProof() {
    const shown = this.detail;
    try {
      await apiDownload(`/partner/instructions/${shown.row.id}/proof`, shown.proof.filename);
    } catch (error) {
      showToast(error.message, "error");
    }
  }

  async submit(event) {
    event.preventDefault();
    const form = event.target;
    const shown = this.detail;
    if (!shown || this.saving) return;
    const acceptance = form.dataset.action === "acceptance";
    const file = acceptance ? null : form.elements.file.files[0];
    if (file && file.size > MAX_PROOF_BYTES) {
      showToast("Nachweisdatei ist zu groß (maximal 10 MiB erlaubt).", "error");
      return;
    }
    const buttons = [...this.content.querySelectorAll("button[type='submit']")];
    this.saving = true;
    this.dropDetailRequest();
    buttons.forEach((button) => { button.disabled = true; });
    try {
      const detail = acceptance ? await this.accept(shown, form) : await this.confirm(shown, form, file);
      showToast(!acceptance ? "Durchführung bestätigt." : shown.row.acceptedAt ? "Termin gespeichert."
        : "Einschulung angenommen.", "success");
      if (this.detail === shown) this.show(detail);
      this.load();
    } catch (error) {
      showToast(error.message, "error");
      // 404/409: the case changed meanwhile, show its current state. Other errors keep the entries.
      if ([404, 409].includes(error.status)) {
        if (this.detail === shown) this.openDetails(shown.row.id);
        this.load();
      }
    } finally {
      this.saving = false;
      buttons.forEach((button) => { button.disabled = false; });
    }
  }

  accept(shown, form) {
    return apiFetch(`/partner/instructions/${shown.row.id}/acceptance`, {
      method: "PUT",
      body: JSON.stringify({ revision: shown.revision, appointmentOn: form.elements.appointmentOn.value || null }),
    });
  }

  confirm(shown, form, file) {
    const body = new FormData();
    body.append("revision", shown.revision);
    for (const name of ["proofType", "performedOn", "note"]) body.append(name, form.elements[name].value);
    body.append("performedBy", shown.loginPersonName ?? form.elements.performedBy.value);
    body.append("personalLogin", String(Boolean(shown.loginPersonName)));
    body.append("confirmed", String(form.elements.confirmed.checked));
    if (file) body.append("file", file);
    return apiFetchForm(`/partner/instructions/${shown.row.id}/confirmation`, body);
  }
}

customElements.define("partner-instruction-list-page", PartnerInstructionListPage);
