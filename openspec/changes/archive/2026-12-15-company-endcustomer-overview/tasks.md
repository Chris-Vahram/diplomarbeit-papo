## 1. Backend: Firmenzugriff auf Endkunden

- [x] 1.1 Tests zuerst: `GET /api/company/customers` liefert alle Endkunden der Partner der eigenen Firma (Portal und Shop, auch von deaktivierten Partnern) mit Partnername, Partnernummer, Aktiv-Kennzeichen und letztem Bestelldatum; Endkunden einer zweiten Firma fehlen; Partnerrolle → 403, ohne Login → 401.
- [x] 1.2 `CompanyCustomerResource`, `KundeService.listForCompany` (eine Abfrage mit `join fetch` auf den Partner, D2), `CompanyKundeDto` mit eingebettetem `KundeDto` (D3). 1.1 grün.
- [x] 1.3 Tests zuerst: `GET /api/company/customers/{id}` liefert Stammdaten, Partner, DOI-Daten, Ermächtigung (Zeitpunkt, Textversionen; `null` bei Bestand und Shop) und Bestellungen (neueste zuerst); fremde oder unbekannte ID → 404 „Kunde nicht gefunden.“
- [x] 1.4 `findForCompanyOrThrow`, `detailForCompany`, `CompanyKundeDetailDto` (D2, D3). 1.3 grün.

## 2. Backend: Bearbeitung und letzte Änderung

- [x] 2.1 Tests zuerst: Firma ändert Adresse eines bestätigten Portal-Endkunden → gespeichert, DOI bleibt bestätigt; Firma ändert E-Mail → `DOI_OFFEN`, DOI-Mail mit Besitzer-Partner und Partnerinfo in der Outbox; fehlendes Pflichtfeld → 400, nichts geändert; `ABGELAUFEN` → 409; Shop-Endkunde → 409 „Shop-Endkunden pflegen ihre Daten selbst.“; fremde ID → 404; Partnerrolle → 403; zusätzliches Partnerfeld im Body ändert den Besitzer nicht; bestehende Bestellungen behalten ihre gespeicherten Kundendaten.
- [x] 2.2 Tests zuerst: Bearbeitung durch Firma setzt `lastChangedAt`, Rolle `COMPANY` und Login-Subjekt; Bearbeitung durch Partner setzt Rolle `PARTNER`; Anlage, DOI-Bestätigung, Erinnerung und Löschschritte ändern die Werte nicht; Partner-Antworten enthalten Zeitpunkt und Rolle, aber kein Subjekt.
- [x] 2.3 Spalten `lastChangedAt`, `lastChangedByRole`, `lastChangedBySubject` an `Kunde` (D4); gemeinsame Methode `applyUpdate` für Partner- und Firmenweg, `updateForCompany` mit Shop- und Ablauf-Sperre (D1, D5, D7); `PUT /api/company/customers/{id}`; Kommentar in `KundeResource` anpassen. 2.1 und 2.2 grün, gesamte Backend-Suite grün (`-Dquarkus.http.test-port=8091`).

## 3. Frontend

- [x] 3.1 Route `/company/customers` mit Titel „Endkunden“, Icon und Navigationseintrag direkt nach „Partnerverwaltung“ in `lib/router.js`.
- [x] 3.2 `company-customer-list-page.js`: Tabelle (Name mit Herkunft, Partner mit Inaktiv-Kennzeichen, DOI-Badge, Ort, Anlagedatum, letzte Bestellung), Suche über Name, Firmenname, Vor-/Nachname, E-Mail, Ort; Filter Partner, DOI-Status (inkl. „ohne DOI“), Herkunft; Leer- und Fehlerzustand auf Deutsch.
- [x] 3.3 Detail-Modal: Stammdaten, Rechnungs- und Lieferadresse („wie Rechnungsadresse“), Partner, DOI-Verlauf, Ermächtigung bzw. „keine Ermächtigung erfasst“, Bestellungen, „Zuletzt geändert von Firma/Partner am …“ bzw. „keine Angabe“; „Bearbeiten“ nur für Portal-Endkunden außerhalb von `ABGELAUFEN`.
- [x] 3.4 `customer-dialog.js`: Attribut `endpoint` (Standard `/partner/customers`), Partner als nur lesbare Zeile im Firmenmodus, Hinweis bei E-Mail-Änderung wie beim Partner; im Partner-Dialog „Zuletzt von der Firma geändert am …“, wenn `lastChangedByRole == COMPANY` (D8).
- [x] 3.5 Playwright Desktop/Mobile: Firma sucht und filtert, öffnet Detail, korrigiert Adresse, ändert E-Mail (Status „offen“, Mail in Mailpit); Partner sieht danach den Firmenhinweis; Shop- und abgelaufene Endkunden ohne „Bearbeiten“; `node --check` für geänderte JS-Dateien.

## 4. Dokumentation und Abschluss

- [x] 4.1 `Documentation/Abweichungen_Pflichtenheft.md` A-11 prüfen und an die Umsetzung angleichen (Status, Change); Aufgabe 3T im Aufgabenplan auf erledigt setzen; FSD-Abschnitt Endkundenverwaltung nachziehen.
- [x] 4.2 Qualitätsprüfung (`partnerportal-quality`), `openspec validate --strict`, `git diff --check`; Change archivieren.
