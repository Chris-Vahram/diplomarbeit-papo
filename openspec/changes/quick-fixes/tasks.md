## 1. Dashboard: period in chart cards (point 7, essential)

- [ ] 1.1 Extract the period text in `frontend/src/lib/dashboard-ui.js` into an exported function (preset name + dates, custom range dates, "Gesamter Zeitraum"); picker label unchanged
- [ ] 1.2 Card title "Top-Endkunden · <Zeitraum>" plus subline "Bestellwert aller Bestellungen" in `frontend/src/pages/partner-dashboard-page.js`
- [ ] 1.3 Card title "Bestellstatus · <Zeitraum>" in the same file
- [ ] 1.4 Check the titles in the browser for preset, Von/Bis and "Gesamter Zeitraum", desktop and 375 px

## 2. Tax-identifier form (point 10, essential)

- [ ] 2.1 Rename the option to "Steuernummer (Finanzamt)" and add the hint under "Steuerart" in `frontend/src/lib/tax-identifier-fields.js`
- [ ] 2.2 Check in the browser: create a partner with `AT` + Steuernummer; empty value is rejected; company profile shows the same hint

## 3. Documentation (essential)

- [ ] 3.1 Add deviation A-04 (UID optional, one tax identifier stays required; status *mit Firma abzustimmen*) to `Documentation/Abweichungen_Pflichtenheft.md`
- [ ] 3.2 Correct the assumption "Backend schon optional" for point 10 in `Specification/FIRMENFEEDBACK_2026-11-03.md` and mark points 7 and 10 as done with a reference to A-04

## 4. Checks

- [ ] 4.1 `node --check` on the changed JavaScript files and `git diff --check`
- [ ] 4.2 `openspec validate quick-fixes --strict`
