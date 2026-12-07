## 1. Dashboard: period in chart cards (point 7, essential)

- [x] 1.1 Extract the period text in `frontend/src/lib/dashboard-ui.js` into an exported function (preset name + dates, custom range dates, "Gesamter Zeitraum"); picker label unchanged
- [x] 1.2 Card title "Top-Endkunden · <Zeitraum>" plus subline "Bestellwert aller Bestellungen" in `frontend/src/pages/partner-dashboard-page.js`
- [x] 1.3 Card title "Bestellstatus · <Zeitraum>" in the same file
- [x] 1.4 Check the titles in the browser for preset, Von/Bis and "Gesamter Zeitraum", desktop and 375 px

## 2. Tax-identifier form (point 10, essential)

- [x] 2.1 Rename the option to "Steuernummer (Finanzamt)" and add the hint under "Steuerart" in `frontend/src/lib/tax-identifier-fields.js`
- [x] 2.2 Check in the browser: create a partner with `AT` + Steuernummer; empty value is rejected; company profile shows the same hint
- [x] 2.3 Steuerart first with "Bitte auswählen" (no default), value label and placeholder follow the type, value disabled until chosen
- [x] 2.4 Partner dialog as steps (`lib/form-steps.js`): Stammdaten, Anschrift, Steuer, Provision & Notiz, Übersicht; progress line through clickable circles with labels alternating above/below; values kept on every jump; Übersicht with missing fields and "Ändern" links, "Speichern" only when complete; edit opens on the Übersicht
- [x] 2.5 Partner dialog asks "Eingaben verwerfen?" before closing via ×, backdrop or Escape once a field changed (`modal-dialog` attribute `confirm-discard`); no question without changes or after saving
- [x] 2.6 Constant partner dialog height on desktop: steps stacked in one grid cell (inactive ones invisible), Übersicht with fixed row count, one-line status and truncated values
- [x] 2.7 Even spacing in the constant-height dialog: steps vertically centered, Übersicht in four columns with a two-line status, note label shortened to "Interne Notiz"

## 2b. Endkunden table (partner)

- [x] 2b.1 Constant row height in "Meine Endkunden": fixed column widths, two-line clamp for name/address, one-line DOI detail with tooltip, fixed action slots; check 1024/1280/1440 px
- [x] 2b.2 "Inaktiv" badge only for Endkunden with at least one order; without orders only "Noch keine Bestellung" (filter unchanged)
- [x] 2b.3 Table toolbar: search and filters in one row (selects sized to the chosen option, flexible search); check "Meine Endkunden" with short and long choices, other tables and 375 px

## 2c. Portal shell

- [x] 2c.1 Sidebar and topbar stay fixed while scrolling (sticky; `overflow-x: clip` on tablets/phones; sticky cart/summary offset below the topbar); check desktop, 800 px, 375 px, mobile drawer and dialogs above the topbar

## 3. Documentation (essential)

- [x] 3.1 Add deviation A-05 (UID optional, one tax identifier stays required; status *mit Firma abzustimmen*) to `Documentation/Abweichungen_Pflichtenheft.md`
- [x] 3.2 Correct the assumption "Backend schon optional" for point 10 in `Specification/FIRMENFEEDBACK_2026-11-03.md` and mark points 7 and 10 as done with a reference to A-05

## 4. Checks

- [x] 4.1 `node --check` on the changed JavaScript files and `git diff --check`
- [x] 4.2 `openspec validate quick-fixes --strict`
