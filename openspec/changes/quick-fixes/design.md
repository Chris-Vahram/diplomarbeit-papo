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
- The partner dialog is grouped by topic and "Speichern" is always visible.
- Record the remaining difference to the company's request as deviation A-04.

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
5. **Partner dialog in sections.** The dialog is grouped into Allgemein (Partnernummer, Name, Aktiv), Anschrift, Kontakt (E-Mail, Telefon), Steuer, Provision and Intern (Notiz). Each section shows its title in a left column and its fields on the right, separated by a thin rule, so the grouping costs little height. The dialog is 60rem wide; the tax fields take one row (Steuerart, Land, Wert). "Speichern" sits in a footer fixed to the bottom of the dialog, so it stays visible even when the form scrolls (e.g. 1280 × 800 or phones). On phones the section titles move above their fields and the address uses two columns. *Revised 04.12.2026 after review by Tobias:* the ungrouped two-column form was overwhelming.

## Risks / Trade-offs

- [Longer card titles wrap on mobile] → Check at 375 px; the title may wrap to two lines, the period part must not be cut off.
- [The hint also appears in the company profile] → The company itself can also be a small business without a UID, so the hint is correct there too.
- [The company insists on a fully empty tax field] → A-04 asks the company explicitly; if confirmed, a separate change makes the field optional at creation (validator, migration, import).
- [Tax statement "small businesses usually have no UID" is general knowledge, not tax advice] → Phrased as an example in the UI; A-04 is marked *mit Firma abzustimmen*.
