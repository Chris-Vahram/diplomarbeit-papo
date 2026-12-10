## Context

Both points come from the company's test feedback of 03.11.2026 (points 7 and 10) and were clarified in the team on 03./04.12.2026.

- The partner dashboard already has a period picker (presets "Diese Woche" / "Dieser Monat" / "Dieses Jahr", Von/Bis, "Gesamter Zeitraum"). `dashboard-ui.js` builds a period text for the picker label, but the chart cards below do not repeat it. A preset ends today (`presetPeriod` sets `to` = today), so "Dieser Monat" on 04.12. covers 01.12.–04.12.
- The metric cards count only `fulfilled` orders; "Top-Endkunden" and "Bestellstatus" use all orders in the period. That difference is intended but not visible.
- The tax identifier (`business-tax-identifiers`) is required and already allows `AT` + `NATIONAL_TAX_ID` instead of a UID. The form defaults to UID, so testers read "UID is required".

## Goals / Non-Goals

**Goals:**
- Every chart card on the partner dashboard says which period it shows.
- Top-Endkunden states that it is based on the order value of all orders.
- The tax-identifier form makes the "no UID → Steuernummer" path obvious.
- The partner dialog shows one topic at a time, can be navigated freely and saves only complete data.
- Record the remaining difference to the company's request as deviation A-05.

**Non-Goals:**
- Making the tax identifier fully optional (backend validator, `NOT NULL`, startup migration, import).
- Changing the Top-Endkunden calculation to fulfilled only.
- The company dashboard (not part of the feedback).
- The self-registration checkbox (point 11).

## Decisions

1. **One period-text function, used by picker and cards.** Extract the existing label logic from `dashboard-ui.js` into an exported function (e.g. `periodText(page)`), returning:
   - preset: `"<Presetname> (<von>–<bis>)"`, e.g. "Dieser Monat (01.12.–04.12.2026)"
   - custom range: `"<von> – <bis>"`
   - no period: `"Gesamter Zeitraum"`
   The picker label keeps showing only the preset name, as before, so the header stays short. The cards show the full text. *Alternative:* a separate label next to the cards. Rejected, because the title is where the question came up.
   Short date format inside the preset (`01.12.–04.12.2026`): the year is written once if both dates share the same year, otherwise both dates are written in full.
2. **Title format "Top-Endkunden · <Zeitraum>".** The old "im gewählten Zeitraum" is dropped. The period part is set with `escapeHtml`, though it only contains our own text.
3. **Keep "all orders" for Top-Endkunden, add the subline "Bestellwert aller Bestellungen".** The card shows who orders a lot, not a settlement; new customers with open orders should appear. Decided in the team (option a).
4. **Tax form: type first, no default, value label follows the type.** "Steuerart" is the first field and starts on "Bitte auswählen" (required, so an empty choice blocks saving). The value field stays disabled until a type is chosen; its label changes to "UID-Nummer" or "Steuernummer", with an example as placeholder. A hint below the row: "Keine UID (z. B. Kleinunternehmer)? Steuernummer des Finanzamts wählen." Option label "Steuernummer (Finanzamt)". Stored enum values remain unchanged. *Revised 04.12.2026 after review by Tobias:* the first version kept UID as default, which still suggested "UID is required"; an explicit choice makes both paths equal.
5. **Partner dialog as steps.** The dialog shows one step at a time: Stammdaten (Partnernummer, Name, E-Mail, Telefon, Aktiv), Anschrift, Steuer, Provision & Notiz, and finally Übersicht. On top: a progress line with one circle per step; the line runs through all circles and the segment after a complete step is filled. Each circle shows the step number, or turns green (✓, complete) or red (!, something missing) once the step was seen; its title alternates above and below the line. No per-step summary, to keep the line compact. Any step can be opened at any time by clicking its circle; all steps stay in the same form, so nothing entered is lost. The Übersicht lists every value, names missing required fields per step with an "Ändern" link, and "Speichern" is enabled only when every step is complete. Enter in a field moves to the next step. Editing a partner opens directly on the Übersicht. The dialog height stays constant across steps: all steps share one grid cell and inactive steps are only invisible, so the tallest step sets the height, and every step is vertically centered in it so spare room is split above and below instead of collecting above the footer. The Übersicht shows its four sections side by side (two on tablets), reserves five rows per section and two lines for "Vollständig" / "Fehlt: …", and cuts long values with "…" (full text as tooltip), so it never outgrows the input steps. Phones keep the natural height per step. The logic is a small reusable module `frontend/src/lib/form-steps.js`. *Revised 04.12.2026 after three reviews by Tobias:* the ungrouped form was overwhelming, the grouped single page was too tall, and seven steps were too many.
6. **Ask before discarding changes.** `modal-dialog` gets an opt-in attribute `confirm-discard`. Once a field in the dialog was changed since it opened, closing via ×, a click beside the dialog or Escape shows "Eingaben verwerfen?" with "Weiter bearbeiten" (focused) and "Verwerfen". Without changes the dialog closes immediately; closing after a successful save never asks. Only the partner dialog uses it for now. *Alternative:* the browser's `confirm()`. Rejected, because the portal uses its own dialogs and the native one cannot be styled or worded consistently.
7. **Constant row height in "Meine Endkunden".** The DOI column made rows differ (badge only, badge + date, "Reminder senden"). From tablet width the table uses fixed column widths, every row is as tall as the tallest regular case (5rem), name and address show at most two lines and the DOI detail one line (both cut with "…", full text as tooltip), "Noch keine Bestellung" stays on one line with the "Inaktiv" badge below, and the actions sit in fixed slots (main action of equal width, then "Löschen"; an empty slot keeps "Löschen" in place). Below 60rem table width the table scrolls horizontally instead of squeezing. Phone cards are unchanged.
8. **Table search and filters in one row.** In the shared `data-table` toolbar a filter select is as wide as its chosen option (`field-sizing: content`, at most 11rem with "…"), not its longest one, and the search takes the remaining room (7rem to 20rem, starting from 7rem so the row only wraps when even the narrow search does not fit). "Meine Endkunden" fits in one row at 1280 px even with two long choices; the company article table now fits too. Tables with many filters (company orders) and phones still wrap. Browsers without `field-sizing` keep the old select width and may wrap.
9. **Fixed sidebar and topbar.** Sidebar and topbar of the portal shell stay in place while the page scrolls. Both use `position: sticky` (no change to the layout or the markup): the desktop sidebar is one viewport tall and scrolls its own navigation if needed, the topbar sticks at the top with a z-index above the page content (and the period picker) but below dialogs, the mobile navigation drawer and toasts. On tablets and phones the shell clips horizontal overflow with `overflow-x: clip` instead of `hidden`, because `hidden` would make the shell a scroll container and stop the topbar from sticking. Sticky elements inside the page (order summary, cart) start below the topbar.

## Risks / Trade-offs

- [Longer card titles wrap on mobile] → Check at 375 px; the title may wrap to two lines, the period part must not be cut off.
- [The hint also appears in the company profile] → The company itself can also be a small business without a UID, so the hint is correct there too.
- [The company insists on a fully empty tax field] → A-05 asks the company explicitly; if confirmed, a separate change makes the field optional at creation (validator, migration, import).
- [Tax statement "small businesses usually have no UID" is general knowledge, not tax advice] → Phrased as an example in the UI; A-05 is marked *mit Firma abzustimmen*.
