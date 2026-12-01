## 1. Datenmodell und Migration

- [x] 1.1 `Kunde` um DOI-Spalten erweitern (`doiStatus`, `doiDeadline`, `doiConfirmedAt`, `doiExpiredAt`, `doiReminderSentAt`, `doiLegacy`) und Adressspalten per `@AttributeOverrides` nullable machen (D1, D8).
- [x] 1.2 Entitäten `CustomerDoiToken`, `CustomerAuthorization`, `CustomerDeletionLog` anlegen (D2, D5, D6).
- [x] 1.3 `CustomerDoiMigrationService`: `DROP NOT NULL` für Adressspalten von `kunde`, Bestandskunden mit `origin = PORTAL` auf `BESTAETIGT` + `doiLegacy`; idempotent, beim Start ausgeführt. Test auf einer Datenbank mit Altbestand.

## 2. Kundenanlage mit Ermächtigung

- [x] 2.1 Tests zuerst: Anlage ohne eine der vier Checkboxen → 400, nichts gespeichert; ohne E-Mail → 400; gültige Anlage → `DOI_OFFEN`, Frist +14 Tage, Ermächtigungsprotokoll mit Login, Vorgangs-ID und vier Versionen; Platzhalter-Version bei fehlendem Firmentext; Shop-Anlage ohne DOI-Status.
- [x] 2.2 `KundeRequest` (`@NotBlank email`), Anlage-Request mit `authorization`-Objekt, Prüfung im `KundeService`; Versionskennung für Ermächtigungstext (Konstante) und Firmentexte (gekürzter SHA-256 bzw. `PLATZHALTER`); Token erzeugen (Muster `ShopInquiryToken`); `KundeDto` um DOI-Status, Frist, Legacy- und „Daten unvollständig“-Kennzeichen erweitern. 2.1 grün.

## 3. Kunden-Mails

- [x] 3.1 Tests zuerst: Anlage reiht `DOI_REQUEST` und `PARTNER_CUSTOMER_RECORDED` ein; Inhalt nennt Partner, Firma, Frist, Datenschutzhinweis, Link; Umleitungsmodus greift; `linkToken` nach Versand `null`; neuer Token setzt ältere ungesendete Zeilen auf `SKIPPED`; keine Adressen oder Tokens in Logs.
- [x] 3.2 Sendeschleife aus `OrderEmailSender` in gemeinsamen Helfer ziehen, `CustomerEmail`-Entität und Sender, Mailtexte (Deutsch, HTML mit Bestätigungs-Button plus Textfassung, Löschfristen mit Datum) für alle vier Typen. Bestehende `OrderEmail`-Tests bleiben grün. 3.1 grün.

## 4. Öffentliche Bestätigung

- [x] 4.1 Tests zuerst: `preview` liefert Firma, Partner und Datenschutztext, ändert nichts; `confirm` setzt `BESTAETIGT` und `doiConfirmedAt`, Token danach benutzt; unbekannt/benutzt/abgelaufen → gleiche 404-Antwort ohne Kundendaten; Zugriff ohne Login bei abgeschaltetem Shop möglich; Bestätigung nach Reminder reiht `PARTNER_CUSTOMER_CONFIRMED` ein.
- [x] 4.2 `PublicDoiResource` unter `/api/public/doi/*` mit `permit`-Policy und Rate-Limit-Filter; 4.1 grün.
- [x] 4.3 `frontend/bestaetigen.html`: Token aus dem Fragment, Vorschau, Button „Registrierung bestätigen“, Erfolgs- und Fehlermeldung, Firmen-Datenschutztext als sicherer Text; Route `/bestaetigen` in `deploy/caddy/Caddyfile` und `tools/dev_frontend_server.py`.

## 5. Bestellsperre und Wegfall der Inline-Anlage

- [x] 5.1 Tests zuerst: Bestellung (Partner und Firma) für `OFFEN`/`ABGELAUFEN` → 409 mit deutscher Meldung, keine Bestellung/Provision/Mail; für `BESTAETIGT`, Legacy und Shop-Kunden wie bisher; Request mit `newKunde` → 400.
- [x] 5.2 Sperre in `OrderService`, `OrderRequest.newKunde` und Zweig in `resolveKunde` entfernen (D9, D10). 5.1 grün.
- [x] 5.3 Bestehende Tests mit Inline-Neukunden (`OrderResourceTest`, `OrderEmailTest`/`OrderEmailTestSupport`, Dashboard-, Export-, Tenancy-Tests) auf eine Testhilfe für bestätigte Kunden umstellen; `DemoDataSeeder` legt bestätigte Kunden sowie je einen Demo-Kunden in `OFFEN` und `ABGELAUFEN` an.

## 6. Ablauf, Reminder, Löschung, E-Mail-Änderung

- [x] 6.1 Tests zuerst (mit steuerbarer Uhr): Fristablauf → `ABGELAUFEN`, nur Vor-/Nachname und E-Mail bleiben, Token ungültig, Log `PARTIAL`; Bearbeiten bei `ABGELAUFEN` → 409; Reminder einmal möglich (neuer 7-Tage-Link, Mail), zweiter oder bei anderem Status → 409; Reminder-Link verfallen oder 7 Tage ohne Reminder → Kunde, Tokens, Kundenmails gelöscht, Log `FINAL` ohne Personendaten; Ermächtigungsprotokoll bleibt; E-Mail-Änderung (auch bei bestätigten und Legacy-Kunden) → `OFFEN`, neuer Link, neue Frist, Mails; unveränderte E-Mail → kein Statuswechsel; fremder Kunde → 404.
- [x] 6.2 `CustomerDoiJob` (stündlich, je Kunde eigene Transaktion), Reminder-Endpunkt für Partner, E-Mail-Änderungslogik in `KundeService.update` (D7). 6.1 grün.

## 7. Frontend Partner

- [x] 7.1 Anlage-Dialog: E-Mail Pflicht, vier Pflicht-Checkboxen mit Ermächtigungstext und Links zu den Firmentexten, deutsche Validierungsmeldungen; Bearbeiten-Dialog: E-Mail Pflicht, Hinweis bei geänderter E-Mail.
- [x] 7.2 „Meine Endkunden“: DOI-Status-Badge mit Datum, „Bestand vor DOI“, „Daten unvollständig“, Aktion „Reminder senden“ nur bei `ABGELAUFEN` ohne Reminder, kein „Bearbeiten“ bei `ABGELAUFEN`.
- [x] 7.3 Bestell-Wizard: Schritt „Neuer Endkunde“ und Entwurfslogik aus `partner-order-new-page.js`/`lib/order-form.js` entfernen; „Neuen Kunden anlegen“ öffnet den Anlage-Dialog; unbestätigte Kunden mit Status sichtbar, nicht wählbar; Hinweis nach Anlage; Warenkorb bleibt erhalten. Firmen-Manuellbestellung ohne Neukunden-Modus.
- [x] 7.4 Playwright-Prüfung Desktop 1280 px und Mobil 390 px: Anlage mit/ohne Checkboxen, Status in Liste und Wizard, Bestätigungsseite (Erfolg, ungültiger Link), Reminder.

## 7a. Manuelles Löschen (Nachtrag 01.12.2026)

- [x] 7a.1 `DELETE /api/partner/customers/{id}`: nur eigene Endkunden ohne Bestellungen (sonst 409), löscht Kunde, Tokens und Kundenmails, Ermächtigungsprotokoll bleibt, Löschprotokoll `MANUAL`. Tests `KundeDeleteTest` (Löschen, Bestellungen → 409, fremd 404, Firma 403, ohne Login 401).
- [x] 7a.2 „Meine Endkunden“: Aktion „Löschen“ nur ohne Bestellungen, Bestätigungsdialog mit Namen; Playwright Desktop 1280 px und Mobil 390 px (Löschen, Abbrechen, keine Aktion bei Kunden mit Bestellungen).

## 8. Dokumentation und Abschluss

- [x] 8.1 `CLAUDE.md` (Key decision Kunde-Pflichtfelder, Inline-Anlage entfällt), FSD, `docs/DATA_MODEL.md`, `Documentation/Abweichungen_Pflichtenheft.md` (Status/Change-Verweise) aktualisieren.
- [x] 8.2 Mailpit-Prüfung aller vier Kundenmail-Typen mit Umlauten; Link aus Mailpit bis zur Bestätigung durchklicken.
- [x] 8.3 Fokussierte Tests, `./mvnw test`, `./mvnw package`, `node --check` für geänderte JS-Dateien, `openspec validate add-customer-double-opt-in --strict`, `git diff --check`, partnerportal-quality und unabhängiger Security-Review (öffentlicher Endpunkt, Token, Löschung).
