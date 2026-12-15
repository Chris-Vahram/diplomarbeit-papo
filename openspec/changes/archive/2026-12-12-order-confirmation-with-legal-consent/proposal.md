## Why

Das Pflichtenheft der Firma (V1.2, §7.2 Schritt 9, §7.2.1, BR-36, T-25) verlangt vor jeder verbindlichen Bestellung eines Partners im Namen eines Endkunden eine ausdrückliche, protokollierte Bestätigung mit drei Pflicht-Checkboxen (fremde Adresse, Widerruf, AGB). Die Test- und Änderungsliste vom 03.11.2026 (Punkt 6) ergänzt: Der Endkunde erhält nach Bestelleingang eine Bestätigung einschließlich der geltenden AGB, der Partner eine eigene, vereinfachte Eingangsbestätigung. Heute sendet PAPO eine Bestellung ohne jede Bestätigung ab, und die Kundenmail enthält keine Rechtstexte. Die Bestätigung ergänzt die Ermächtigung bei der Kundenanlage (`customer-double-opt-in`) und ersetzt sie nicht.

## What Changes

- Der Schritt „Übersicht“ im Bestell-Wizard zeigt direkt vor dem Absenden die Rechnungs- und Lieferadresse, den Warenkorb, einen Hinweistext und drei Pflicht-Checkboxen (Sie-Form, Abweichung A-07):
  1. „Ich bestätige, dass ich zur Bestellung an eine fremde Adresse berechtigt bin.“
  2. „Der Endkunde wurde über die Widerrufsbelehrung informiert.“
  3. „Der Endkunde hat die AGB akzeptiert.“
- **BREAKING (API):** `POST /api/partner/orders` und `POST /api/company/orders` verlangen ein Bestätigungsobjekt mit den drei Häkchen und den angezeigten Versionen von AGB und Widerrufsbelehrung. Ohne alle drei Häkchen antwortet der Server mit 400; weicht eine angezeigte Version vom aktuellen Stand ab, mit 409 („Die Rechtstexte wurden geändert, bitte neu bestätigen.“). Nichts wird gespeichert.
- Neues Bestätigungsprotokoll je Bestellung in eigener Tabelle, in derselben Transaktion wie die Bestellung: Bestellung, Partner, Endkunde, Firma, bestätigende Rolle und Login, Zeitpunkt, Status der drei Checkboxen, Version des Hinweistexts, der AGB und der Widerrufsbelehrung.
- Die manuelle Bestellung durch die Firma verlangt dieselben drei Checkboxen; das Firmen-Modal zeigt davor Adresse und Warenkorb. Das Protokoll hält die Rolle „Firma“ fest.
- Neue Versionsablage für Rechtstexte: Jede Fassung von AGB, Widerrufsbelehrung und Datenschutzerklärung wird unveränderlich unter ihrer Versionskennung gespeichert (beim Speichern im Firmenprofil, bei jeder Zustimmung und einmalig beim Start für die aktuellen Texte).
- Neue öffentliche Seite `/rechtstexte/<art>/<version>` ohne Login: zeigt genau die angefragte Fassung mit Datum, Drucken/Als PDF speichern und Herunterladen.
- Die Bestellbestätigung an den Endkunden (Portal und Shop) enthält Links auf AGB und Widerrufsbelehrung in der bei der Bestellung gültigen Fassung. Die Partner-Mail nennt zusätzlich Datum und Uhrzeit der erfassten Bestätigung.
- Die Bestelldetailansicht der Firma zeigt „Bestätigt am … durch …“ samt Textversionen, ältere Bestellungen „Keine Bestätigung (vor Einführung)“.
- Solange ein Rechtstext fehlt, zeigen Übersicht, Rechtstext-Seite und Kundenmail: „Platzhalter – kein gültiger Rechtstext. Testbetrieb: Es wird keine echte Bestellung ausgelöst.“ Bestellungen bleiben möglich.
- Neue Abweichungen A-07 (Sie-Form, Wortlaut der Checkboxen 2 und 3) und A-08 (Rechtstexte als Link statt Anhang; DOI-Versionen vor Einführung ohne Link) mit Rückfragen an die Firma.

## Capabilities

### New Capabilities
- `order-legal-confirmation`: Hinweistext und drei Pflicht-Checkboxen vor dem Absenden (Partner und Firma), serverseitige Prüfung inkl. Versionsabgleich, Bestätigungsprotokoll, Anzeige für die Firma, Platzhalter-Hinweis.
- `legal-text-versions`: unveränderliche Ablage aller Rechtstext-Fassungen unter ihrer Versionskennung und öffentliche, druck- und speicherbare Rechtstext-Seite je Fassung.

### Modified Capabilities
- `partner-order-wizard`: Der Schritt „Übersicht“ zeigt Adresse, Hinweistext und Checkboxen; „Bestellung aufgeben“ ist erst nach allen drei Häkchen möglich; eine 409 führt zur erneuten Bestätigung.
- `order-management`: Jede neue Portal-Bestellung (Partner und manuelle Firmenbestellung) speichert die Versionen der Rechtstexte und braucht eine vollständige Bestätigung.
- `order-emails` (noch im offenen Change `send-order-emails`): nur neue Anforderung „Rechtstexte in der Bestellbestätigung“ und Bestätigungshinweis in der Partner-Mail; bestehende Anforderungen bleiben unverändert.

## Impact

- **Backend:** `order/` (`OrderRequest`, `CompanyOrderRequest`, `OrderService`, `Order` um Rechtstext-Versionen, `OrderDto` um Bestätigung für die Firma), neues Paket für das Bestätigungsprotokoll, `doi/LegalVersions` (Hinweistext-Version, Versionsablage), `business/CompanyProfileService` (Fassung beim Speichern ablegen), neuer öffentlicher Endpunkt für Rechtstext-Fassungen mit Rate-Limit, `mail/OrderEmailContent` (Links, Bestätigungssatz), Endpunkt für die Bestätigungstexte für beide Rollen.
- **Frontend:** `partner-order-new-page.js` (Übersicht), `company-order-list-page.js` (Modal und Detail), neue statische Seite `rechtstexte.html`; Routing in `deploy/caddy/Caddyfile` und `tools/dev_frontend_server.py`.
- **Tests:** alle Tests, die Bestellungen per API anlegen, brauchen das Bestätigungsobjekt (gemeinsame Testhilfe); neue Tests für T-25, Protokoll, Rollback, 409, Rechtstext-Seite, Mailinhalt.
- **Dokumentation:** `Documentation/Abweichungen_Pflichtenheft.md` (A-07, A-08), `Specification/AUFGABENPLAN_2026-12.md` (1T), Checkliste „Vor echten Daten“ (echte Rechtstexte hinterlegen).
- **Betrieb:** Auf der VM sind die Rechtstexte Platzhalter; der Hinweis ist dort sichtbar. Mail-Umleitung bleibt aktiv.
- **Nicht im Umfang:** Auftragsstatus `ENTWURF`/`DOI_WARTET`, getrennte Rechnungs- und Lieferadresse (2T), PDF-Anhang, Protokollierung abgelehnter Versuche, Checkboxen im Shop-Checkout (bestehendes AGB-Häkchen bleibt), Anzeige des Protokolls für Partner.
