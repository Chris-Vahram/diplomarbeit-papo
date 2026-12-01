## Why

Das Pflichtenheft der Firma (V1.2, §7.2, §8.1–8.3, BR-06/BR-07, T-02/T-03) verlangt bei jeder Neuanlage eines Endkunden durch einen Partner eine protokollierte Ermächtigung und ein Double-Opt-In (DOI); ohne bestätigtes DOI darf keine verbindliche Bestellung abgesendet werden. In der Test- und Änderungsliste vom 03.11.2026 (Punkt 3) ist das die oberste Priorität der Firma. Heute legt PAPO Endkunden ohne Zustimmung und ohne E-Mail-Pflicht an und erlaubt sofort Bestellungen.

## What Changes

- Neuanlage eines Endkunden im Portal verlangt vier Pflicht-Checkboxen: Ermächtigung (Text nach §8.1), Datenschutzerklärung, Widerruf, AGB. Protokolliert werden Partner, Login, Zeitpunkt, Vorgangs-ID und die Versionen der bestätigten Texte.
- **BREAKING (fachlich):** E-Mail wird Pflichtfeld für Portal-Endkunden, bei Neuanlage und beim Bearbeiten (Chris hat am 30.11.2026 zugestimmt; die gesperrte Entscheidung „Pflicht nur Nachname + Adresse“ wird angepasst).
- Neuer DOI-Status je Portal-Endkunde: `DOI_OFFEN` → `DOI_BESTAETIGT`; nach 14 Tagen ohne Bestätigung `DOI_ABGELAUFEN` (alle Daten außer Name und E-Mail gelöscht); der Partner kann einmalig einen Reminder senden (Link 7 Tage gültig); danach vollständige Löschung mit Protokoll (`GELOESCHT`). Das ist eine dokumentierte Abweichung (A-01 in `Documentation/Abweichungen_Pflichtenheft.md`).
- E-Mails über die bestehende Outbox-Infrastruktur: DOI-Mail an den Endkunden (Partner als Vorbereiter erkennbar, Datenschutzinformation, Link zur Datenschutzerklärung der Firma), Reminder, Info-Mail an den Partner bei Anlage (Hinweis: Bestellung erst nach Bestätigung) und bei Bestätigung nach Reminder (Hinweis: Daten neu erfassen).
- Öffentliche Bestätigungsseite ohne Login; die Bestätigung erfolgt per Klick auf einer Seite, nicht beim bloßen Aufruf des Links.
- Bestellsperre serverseitig: Bestellungen für Portal-Endkunden ohne `DOI_BESTAETIGT` werden abgelehnt.
- **BREAKING:** Die Anlage eines neuen Endkunden innerhalb der Bestellung (`OrderRequest.newKunde`, Schritt „Neuer Endkunde“ im Bestell-Wizard) entfällt. Neue Endkunden werden über den Anlage-Dialog gespeichert und sind erst nach Bestätigung bestellbar.
- Jede Änderung der E-Mail-Adresse setzt den Endkunden auf `DOI_OFFEN` zurück (neuer Link, neue 14-Tage-Frist).
- Bestandskunden aus dem Portal werden auf `DOI_BESTAETIGT` gesetzt und als „Bestand vor DOI“ gekennzeichnet (Abweichung A-03). Shop-Endkunden sind nicht betroffen.

## Capabilities

### New Capabilities
- `customer-double-opt-in`: Ermächtigung bei Kundenanlage, DOI-Lebenszyklus mit Fristen, Reminder, Löschung und Löschprotokoll, DOI-/Partner-Mails, öffentliche Bestätigungsseite, Bestellsperre.

### Modified Capabilities
- `customer-management`: E-Mail wird Pflicht; Anlage verlangt die Pflicht-Checkboxen; E-Mail-Änderung setzt DOI zurück; Anlage innerhalb der Bestellung entfällt; Liste zeigt DOI-Status.
- `order-management`: Neukunden-Modus im Bestellformular entfällt; Bestellung nur für bestätigte Portal-Endkunden.
- `partner-order-wizard`: Schritt „Neuer Endkunde“ und Entwurfs-Ablauf entfallen; „Neuen Kunden anlegen“ öffnet den Anlage-Dialog; unbestätigte Endkunden sind sichtbar, aber nicht wählbar.

## Impact

- **Backend:** `customer/` (Kunde-Felder, Request-Validierung, Service), neues Paket für DOI (Token, Zustimmungsprotokoll, Löschprotokoll, Scheduler-Job), `order/OrderService` + `OrderRequest` (Sperre, `newKunde` entfernt), `mail/` (neue Outbox-Tabelle für Kundenmails, gemeinsame Sendelogik), Migration für Bestandskunden und für nullable Adressspalten der Tabelle `kunde`, neuer öffentlicher API-Pfad in `application.properties`.
- **Frontend:** `partner-customer-list-page.js` (Checkboxen, Status, Reminder), `partner-order-new-page.js` + `lib/order-form.js` (Wizard ohne Neukunden-Schritt), neue öffentliche Seite `bestaetigen.html`; Routing in `deploy/caddy/Caddyfile` und `tools/dev_frontend_server.py`.
- **Tests:** Tests mit Inline-Neukunden (`OrderResourceTest`, `OrderEmailTest`, Dashboard-, Export- und Tenancy-Tests) müssen auf gespeicherte, bestätigte Endkunden umgestellt werden; `DemoDataSeeder` legt bestätigte Endkunden an.
- **Dokumentation:** `CLAUDE.md` (Key decision Kunde-Pflichtfelder), FSD, `Documentation/Abweichungen_Pflichtenheft.md`.
- **Betrieb:** Auf der VM greift die bestehende Mail-Umleitung; DOI-Mails landen bis zu echten Daten im Test-Postfach. Rechtstexte der Firma sind auf der VM noch Platzhalter.
- **Nicht im Umfang:** Bestell-Checkboxen nach §7.2.1 und AGB-Anhang (eigener Change), restliche Pflichtfelder nach §8.3 (A-02), Auftragsstatus `ENTWURF`/`DOI_WARTET`, Firmen-Übersicht aller Endkunden, Endkunden-Login, DOI für Shop-Kunden, erneutes Senden während `DOI_OFFEN`.
