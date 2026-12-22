// Instruction cases (customer-instruction spec): status shown to company and partner. Acceptance and
// appointment belong to the assignment, the stored status stays ZUGETEILT (design C0).
import { formatDate } from "./format.js";
import { escapeHtml } from "./html.js";

// Label and existing badge color per shown status.
export const INSTRUCTION_STATUS = {
  ZUTEILUNG_ERFORDERLICH: ["Zuteilung nötig", "submitted"],
  ZUGETEILT: ["Zugeteilt", "reviewed"],
  ANGENOMMEN: ["Angenommen", "active"],
  TERMINIERT: ["Terminiert", "active"],
  NACHWEIS_VORHANDEN: ["Nachweis vorhanden", "fulfilled"],
  KEINE_BERECHTIGTE_PERSON: ["Keine berechtigte Person", "inactive"],
};

export function instructionStatus(row) {
  if (row.status !== "ZUGETEILT" || !row.acceptedAt) return row.status;
  return row.appointmentOn ? "TERMINIERT" : "ANGENOMMEN";
}

export function instructionStatusHtml(row) {
  const [label, color] = INSTRUCTION_STATUS[instructionStatus(row)];
  return `<span class="status-badge status-badge--${color}">${label}</span>${row.corrected
    ? ` <span class="status-badge status-badge--inactive">Korrigiert</span>` : ""}`;
}

// Rows for the detail list; the paper form gets a download button (data-proof).
export function proofEntries(proof) {
  if (!proof) return [];
  return [
    ["Durchgeführt am", formatDate(proof.performedOn)],
    ["Durchgeführt von", `${escapeHtml(proof.performedBy)}<br>${proof.personalLogin
      ? "Mit persönlichem Login bestätigt" : "Person nicht nachgewiesen"}`],
    ...(proof.note ? [["Bemerkung", escapeHtml(proof.note).replaceAll("\n", "<br>")]] : []),
    ["Nachweis", proof.type === "PAPER"
      ? `<button type="button" class="button-link" data-proof>${escapeHtml(proof.filename)}</button>`
      : "Onlineformular"],
  ];
}
