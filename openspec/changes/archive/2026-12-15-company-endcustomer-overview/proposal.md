## Why

Die Firma braucht für ihre interne Verwaltung eine Übersicht über alle registrierten Endkunden: suchen, einsehen, bei Bedarf bearbeiten, mit DOI-Status und Zuordnung zum Partner (Test- und Änderungsliste vom 03.11.2026, Punkt 4; Pflichtenheft V1.2 §4 Rolle „Firmen-Backend“, §14, §15). Heute sieht die Firma einen Endkunden nur indirekt über eine Bestellung; Endkunden ohne Bestellung, offene DOIs und fehlerhafte Daten bleiben für sie unsichtbar. Mit `add-customer-master-data` (15.12.2026) stehen die Kundenfelder fest, die Übersicht kann jetzt darauf aufsetzen (Aufgabe 3T im Aufgabenplan).

## What Changes

- Neue Firmenseite „Endkunden“ (`#/company/customers`) in der Firmennavigation: alle Endkunden aller Partner der eigenen Firma, Portal- und Shop-Endkunden, mit Suche (Name, Firmenname, E-Mail, Ort) und Filtern nach Partner, DOI-Status und Herkunft. Spalten: Name, Partner, DOI-Status, Ort, Anlagedatum, letzte Bestellung.
- Detailansicht je Endkunde: Stammdaten, Rechnungs- und Lieferadresse, zugeordneter Partner (auch wenn deaktiviert), DOI-Verlauf (Frist, bestätigt am, Erinnerung), Ermächtigungsprotokoll (Zeitpunkt, Textversionen), Bestellungen des Endkunden und „zuletzt geändert von … am …“.
- Die Firma kann Portal-Endkunden mit denselben Pflichtfeldern und Regeln wie der Partner bearbeiten: Eine geänderte E-Mail startet das DOI neu, Endkunden in `DOI_ABGELAUFEN` sind gesperrt. Shop-Endkunden sind für die Firma nur lesbar.
- Neue Angabe „zuletzt geändert“ am Endkunden (Zeitpunkt, Rolle Firma/Partner, Login), gesetzt bei jeder Bearbeitung durch Firma oder Partner. Der Partner sieht im Bearbeiten-Dialog, wenn die Firma zuletzt geändert hat.
- Neue API `GET /api/company/customers`, `GET /api/company/customers/{id}`, `PUT /api/company/customers/{id}` (Rolle `company`, getrennt nach Firma). Endkunden fremder Firmen liefern 404.
- Nicht enthalten (Abweichung A-11 mit Rückfragen an die Firma): Umhängen eines Endkunden auf einen anderen Partner („Zuteilungen“), Löschen durch die Firma, vollständiges Änderungsprotokoll und Protokoll abgewiesener Zugriffe auf fremde Endkunden.

## Capabilities

### New Capabilities
- `company-customer-management`: Endkundenübersicht, Detailansicht und Bearbeitung durch die Firma, getrennt nach Firma; Kennzeichnung der letzten Änderung.

### Modified Capabilities
- `customer-management`: Die Firma sieht Endkunden nicht mehr nur über Bestellungen, sondern alle Endkunden ihrer Partner; Partner-Bearbeitungen setzen die Angabe „zuletzt geändert“, der Bearbeiten-Dialog zeigt eine Änderung durch die Firma.
- `customer-double-opt-in`: Der DOI-Neustart bei geänderter E-Mail gilt auch, wenn die Firma die E-Mail ändert.
- `frontend-shell`: Firmennavigation erhält den Eintrag „Endkunden“.

## Impact

- Backend: neue `CompanyCustomerResource` und Firmen-Methoden in `KundeService` (Liste, Detail, Update über `CurrentCompany`); `Kunde` erhält drei nullable Spalten für die letzte Änderung (Hibernate `update`, keine Migration nötig); `KundeDto` bzw. neues Detail-DTO mit Partner, Ermächtigung und Bestellungen.
- Frontend: neue Seite `company-customer-list-page.js`, Route und Navigationseintrag in `lib/router.js`; `customer-dialog.js` wird für den Firmen-Endpunkt nutzbar (ohne Einwilligungs-Checkboxen beim Bearbeiten).
- Dokumentation: `Documentation/Abweichungen_Pflichtenheft.md` A-11; Status 3T in `Specification/AUFGABENPLAN_2026-12-03.md`.
- Später nutzbar für 3C (Datenexport Endkunden), das dieselbe Kundenliste je Firma braucht.
