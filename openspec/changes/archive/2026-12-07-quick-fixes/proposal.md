## Why

The company's test feedback of 03.11.2026 (`Specification/FIRMENFEEDBACK_2026-11-03.md`) raised two small points that are confusing in the current test version. Point 7: the "Top-Endkunden" card on the partner dashboard says "im gewählten Zeitraum" without naming the period. Point 10: the company asks for the UID to be optional when creating a partner, because not every partner has one. The second point is already covered functionally: the tax identifier can be a national tax number (Steuernummer) instead of a UID. But the form does not make that visible, because the default is `AT` + UID.

## What Changes

- Partner dashboard: the "Top-Endkunden" and "Bestellstatus" card titles show the selected period: the preset name plus dates (e.g. "Dieser Monat (01.12.–31.12.2026)"), only the dates for a custom Von/Bis range, or "Gesamter Zeitraum".
- Partner dashboard: the "Top-Endkunden" card gets the subline "Bestellwert aller Bestellungen". The calculation stays unchanged (all statuses in the period), so the card is not confused with the fulfilled-only revenue card.
- Tax-identifier form (partner creation/edit and company profile): a hint under "Steuerart" explains that businesses without a UID (e.g. small businesses / Kleinunternehmer) choose the tax-office number. The option is renamed from "Nationale Steuernummer" to "Steuernummer (Finanzamt)".
- Partner dialog (company): grouped into steps with a progress line, a review before saving, a question before discarding changes and a constant height (found while testing point 10).
- "Meine Endkunden" (partner): constant row height and aligned actions despite the different DOI states; the "Inaktiv" badge is no longer shown for Endkunden without any order.
- Portal shell: sidebar and topbar stay in place while the page scrolls.
- Documentation: new deviation **A-05** in `Documentation/Abweichungen_Pflichtenheft.md`: the UID is optional, but one tax identifier (UID or Steuernummer) stays required. Status: *mit Firma abzustimmen*. Correct the wrong assumption "Backend schon optional" in `Specification/FIRMENFEEDBACK_2026-11-03.md`.
- Not included: making the tax identifier fully optional (no backend, validation, database, migration or import change), the self-registration checkbox (point 11), and changes to the Top-Endkunden calculation.

## Capabilities

### New Capabilities

_None._

### Modified Capabilities

- `partner-dashboard`: The chart cards name the period they are based on, and Top-Endkunden states its basis.
- `business-tax-identifiers`: The tax-identifier form explains that a Steuernummer can be given instead of a UID.
- `customer-management`: The "Inaktiv" marker is shown only for Endkunden with at least one order.

## Impact

- Frontend only: `frontend/src/lib/dashboard-ui.js` (reusable period text), `frontend/src/pages/partner-dashboard-page.js` (card titles and subline), `frontend/src/lib/tax-identifier-fields.js` (hint and option label; also shown in the company profile, which uses the same component).
- Documentation: `Documentation/Abweichungen_Pflichtenheft.md`, `Specification/FIRMENFEEDBACK_2026-11-03.md`.
- No API, database, migration or import changes. Stored type values (`VAT_ID`, `NATIONAL_TAX_ID`) stay the same.
