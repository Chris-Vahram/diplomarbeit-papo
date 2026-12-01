## Context

Endkunden (`Kunde`) werden heute auf zwei Wegen im Portal angelegt: über den Dialog in „Meine Endkunden“ (`KundeService.create`) und direkt in der Bestellung (`OrderRequest.newKunde` → `OrderService.resolveKunde`). Ein dritter Weg sind Shop-Bestellungen (`ShopOrderService`, `KundeOrigin.SHOP`). Pflicht sind Nachname und Adresse; die E-Mail ist optional.

Vorhandene Bausteine:
- Mail-Outbox `OrderEmail` mit `OrderEmailSender` (Scheduler 30 s, Claim per bedingtem Update, Retry/Backoff, Adress-Maskierung, Umleitungsmodus über `MailConfig`). Die Tabelle `order_email` hat `order_id NOT NULL`.
- Rechtstexte der Firma in `CompanyProfile` (`legalAgb`, `legalDatenschutz`, `legalWiderruf`), ohne Versionierung; fehlende Texte gelten als Platzhalter (`LegalText.missing`).
- Öffentliche statische Seiten (`landing.html`, `datenschutz.html`) über Caddy und `tools/dev_frontend_server.py`; öffentliche Shop-API unter `/api/shop/*` hängt am Shop-Kill-Switch.
- Migrations-Services mit nativen `ALTER TABLE` (z. B. `CompanyTenancyMigrationService`), da Hibernate `update` keine `NOT NULL`-Constraints lockert.
- Token-Muster mit `SecureRandom` und `MessageDigest` in `ShopInquiryToken`.

Fachliche Grundlage: Pflichtenheft §7.2, §8.1–8.3, BR-06/07, T-02/03 sowie die Abweichungen A-01 bis A-03 in `Documentation/Abweichungen_Pflichtenheft.md`.

## Goals / Non-Goals

**Goals:**
- Ermächtigung und DOI nach Pflichtenheft, mit Reminder- und Löschablauf nach A-01.
- Bestellsperre serverseitig, unabhängig vom Frontend.
- Nachvollziehbares Protokoll von Ermächtigung und Löschung ohne personenbezogene Daten.
- Wiederverwendung der bestehenden Mail-Infrastruktur inklusive Umleitung.

**Non-Goals:**
- Bestell-Checkboxen nach §7.2.1, AGB-PDF-Anhang.
- Weitere §8.3-Felder (Anrede, Land, Sprache, Lieferadresse), Kundentyp.
- Auftragsstatus `ENTWURF`/`DOI_WARTET`, gespeicherte Warenkörbe.
- Endkunden-Login, Firmen-Übersicht aller Endkunden, DOI für Shop-Kunden.
- Versionierte Rechtstext-Historie (nur Versionskennung beim Zustimmen).

## Decisions

### D1 — DOI-Status als Spalten am `Kunde`, `GELOESCHT` nur im Löschprotokoll
Neue Spalten: `doiStatus` (Enum `OFFEN`, `BESTAETIGT`, `ABGELAUFEN`, nullable für Shop-Kunden), `doiDeadline`, `doiConfirmedAt`, `doiExpiredAt`, `doiReminderSentAt`, `doiLegacy` (boolean).
`GELOESCHT` wird nicht als Zeile im `kunde` gehalten: Bei der endgültigen Löschung wird der Datensatz entfernt; der Status steht im Löschprotokoll.
- *Alternative:* Grabstein-Zeile im `kunde` mit Status `GELOESCHT`. Verworfen, weil `lastName NOT NULL` gelockert werden müsste, gelöschte Zeilen in jeder Kundenabfrage ausgefiltert werden müssten und eine Zeile ohne Daten keinen Nutzen hat.
- Ein unbestätigter Kunde hat wegen der Bestellsperre nie Bestellungen; das harte Löschen kollidiert also nicht mit Fremdschlüsseln aus `orders`.

### D2 — Token in eigener Tabelle `customer_doi_token`
Spalten: `kunde_id`, `tokenHash` (SHA-256, hex), `kind` (`INITIAL`, `REMINDER`), `expiresAt`, `usedAt`, `createdAt`. Der Klartext-Token (32 Byte `SecureRandom`, Base64URL) existiert nur in der Mail. Ein neuer Token (E-Mail-Änderung, Reminder) invalidiert offene Tokens desselben Kunden.
- *Alternative:* Token-Hash als Spalte am `Kunde`. Möglich, aber eigene Tabelle trennt die Lebensdauer sauber und erleichtert das Löschen.

### D3 — Bestätigung per POST, Token im URL-Fragment
Link-Form: `https://<host>/bestaetigen#<token>`. Die statische Seite `bestaetigen.html` liest das Fragment, lädt mit `POST /api/public/doi/preview` Firmenname, Partnername und Datenschutztext und bestätigt erst per Button mit `POST /api/public/doi/confirm`.
- Das Fragment wird nicht an den Server gesendet und nicht im Referer weitergegeben.
- Mail-Scanner, die Links vorab laden, lösen keine Bestätigung aus (kein GET mit Seiteneffekt).
- Ungültige, benutzte oder abgelaufene Tokens liefern dieselbe Antwort (404, neutraler Text), damit sich keine Kunden-IDs erraten lassen.
- Neuer Permission-Pfad `/api/public/doi/*` mit `policy=permit`, unabhängig von `papo.shop.public-enabled`. Der Rate-Limit-Filter der öffentlichen Shop-Routen (`PublicShopEndpoint`) wird an die DOI-Resource gebunden.

### D4 — Eigene Outbox-Tabelle `customer_email`, gemeinsame Sendelogik
Neue Entität `CustomerEmail` mit `kunde_id` (nullable, damit Zeilen nach Löschung ohne Bezug bleiben können) und den Typen `DOI_REQUEST`, `DOI_REMINDER`, `PARTNER_CUSTOMER_RECORDED`, `PARTNER_CUSTOMER_CONFIRMED`. Status, Retry, Maskierung und Umleitung wie `OrderEmail`. Die Sendeschleife wird aus `OrderEmailSender` in einen gemeinsamen Helfer gezogen, den beide Outboxen nutzen.
- *Alternative:* `order_email.order_id` nullable machen und `kunde_id` ergänzen. Verworfen: Hibernate `update` lockert den `NOT NULL` auf der VM nicht, der Unique-Key (order, type, role) passt fachlich nicht, und Bestellmails würden mit Kundenlogik vermischt.
- Mail-Zeilen werden im selben Transaktionsschritt wie die Statusänderung geschrieben (Outbox-Prinzip). Wie bei `OrderEmail` wird der Mailtext erst beim Senden gerendert (`OrderEmailContent.build` in `prepare`); `customer_email` speichert deshalb den Token-Klartext in `linkToken` bis zum erfolgreichen Versand und setzt ihn danach auf `null` (gleiches Muster wie die Adress-Maskierung). Ein neuer Token für denselben Kunden leert auch `linkToken` älterer, noch nicht gesendeter Zeilen und markiert sie `SKIPPED`.

### D5 — Ermächtigungsprotokoll `customer_authorization`
Spalten: `kundeId` (long, kein FK), `partnerId`, `companyId`, `loginSubject`, `processId` (UUID), `confirmedAt`, `authorizationTextVersion`, `privacyVersion`, `withdrawalVersion`, `termsVersion`. Keine Kundendaten, bleibt nach Löschung bestehen.
- Versionskennung des Ermächtigungstexts: Konstante im Code (`"2026-11-30"`), Text ebenfalls im Code; Änderung des Texts verlangt neue Version.
- Versionskennung der Firmentexte: SHA-256 (gekürzt auf 12 Hex-Zeichen) des Texts zum Zeitpunkt der Zustimmung, bzw. `PLATZHALTER` bei fehlendem Text. So braucht es keine Versionstabelle; der Bestell-Change (§7.2.1) kann denselben Mechanismus nutzen.
- *Alternative:* Tabelle `legal_text_version` mit Historie. Verworfen für jetzt (YAGNI), weil das Pflichtenheft nur die Version, nicht den Text protokolliert verlangt.

### D6 — Löschprotokoll `customer_deletion_log`
Spalten: `kundeId`, `partnerId`, `companyId`, `step` (`PARTIAL` bei `DOI_ABGELAUFEN`, `FINAL` bei `GELOESCHT`), `previousStatus`, `createdAt`, `deletedAt`. Keine Namen oder Adressen.

### D7 — Ein Scheduler-Job, stündlich
`CustomerDoiJob` (`@Scheduled(every = "1h")`, `ConcurrentExecution.SKIP`):
1. `OFFEN` mit `doiDeadline < now` → `ABGELAUFEN`: Adresse, Telefon auf `null`, offene Tokens als benutzt markieren, `doiExpiredAt = now`, Log `PARTIAL`.
2. `ABGELAUFEN` und (Reminder-Token abgelaufen **oder** kein Reminder und `doiExpiredAt + 7 Tage < now`) → Kunde, Tokens und Kundenmails löschen, Log `FINAL`.
Stündlich genügt: Die Frist ist in Kalendertagen angegeben, eine Verzögerung von bis zu einer Stunde ist fachlich unerheblich. Jeder Kunde wird in eigener Transaktion verarbeitet, damit ein Fehler nicht den ganzen Lauf zurückrollt.

### D8 — Adressspalten der Tabelle `kunde` werden nullable
`Address` hat `@Column(nullable = false)`. Für die Teil-Löschung bekommt `Kunde.address` `@AttributeOverrides` mit `nullable = true`; ein Migrations-Service führt auf bestehenden Datenbanken einmalig `ALTER TABLE kunde ALTER COLUMN <spalte> DROP NOT NULL` aus (Muster `CompanyTenancyMigrationService`). Die Pflicht bleibt über die Request-Validierung erhalten; `Partner` ist nicht betroffen.

### D9 — Bestellsperre zentral in `OrderService`
Nach `findOwnedOrThrow` prüft `OrderService`: `origin == PORTAL && doiStatus != BESTAETIGT` → `ApiException(409, …)`. Das gilt auch für Firmen-Manuellbestellungen, da beide denselben Pfad nutzen. Shop-Kunden (`doiStatus == null`) bleiben bestellbar.

### D10 — `OrderRequest.newKunde` entfällt
Feld und Zweig in `resolveKunde` werden entfernt; eine Anfrage ohne `kundeId` liefert 400. Der Wizard-Schritt „Neuer Endkunde“ und der Entwurfs-Ablauf in `lib/order-form.js` entfallen; „Neuen Kunden anlegen“ öffnet denselben Dialog wie „Meine Endkunden“ (Komponente wiederverwenden).

### D11 — Kundenanlage-Request
`KundeRequest` bekommt `@NotBlank email` und ein separates `authorization`-Objekt mit vier Booleans. Die Prüfung „alle vier true“ erfolgt im Service (nicht per Annotation), weil `KundeRequest` auch für Updates genutzt wird, bei denen keine Checkboxen nötig sind. Der Shop baut seinen `KundeRequest` weiterhin selbst und durchläuft den DOI-Pfad nicht (`createEntity(..., SHOP)` setzt keinen DOI-Status).

### D12 — Migration Bestandskunden
`CustomerDoiMigrationService`: `doiStatus = BESTAETIGT, doiLegacy = true where origin = PORTAL and doiStatus is null`. Idempotent. Der `DemoDataSeeder` legt Endkunden direkt als `BESTAETIGT` (nicht legacy) an, zusätzlich je einen Demo-Kunden in `OFFEN` und `ABGELAUFEN`, damit der Ablauf vorführbar ist.

## Risks / Trade-offs

- [Mail kommt nicht an (Spam, Tippfehler)] → E-Mail-Änderung startet neues DOI; nach Ablauf ein Reminder. Kein manuelles Neusenden während `OFFEN` (bewusst, siehe Abweichung A-01).
- [Klartext-Token liegt bis zum Versand in der Outbox] → nach Versand geleert, bei Ablauf/Löschung mitgelöscht; Datenbank ist nicht öffentlich erreichbar.
- [Partner erfasst bestätigte, aber datenlose Kunden nach Reminder nicht neu] → Liste markiert „Daten unvollständig“; die Bestellung scheitert ohnehin an der fehlenden Adresse (Bestellanzeige braucht Adresse). Spec verlangt Adresse bei jedem Bearbeiten.
- [Bestandskunden ohne E-Mail werden beim Bearbeiten gesperrt, weil die neu eingetragene E-Mail ein DOI auslöst] → gewollt (Einwilligung hängt an der Adresse); nur Demo-Daten betroffen.
- [Tests und Seeder nutzen `newKunde`] → Testhilfe zum Anlegen bestätigter Kunden; alle betroffenen Tests umstellen (eigene Task).
- [Platzhalter-Rechtstexte] → Zustimmung wird mit Version `PLATZHALTER` protokolliert; vor echten Daten müssen echte Texte hinterlegt sein (Checkliste „Vor echten Daten“).
- [Löschung gerät mit späteren Bezügen in Konflikt] → Ein Kunde in `OFFEN`/`ABGELAUFEN` kann keine Bestellungen haben (Sperre); falls künftig Bezüge entstehen, schlägt die Löschung fehl und wird geloggt statt still übersprungen.

## Migration Plan

1. Deploy: Hibernate `update` legt neue Spalten und Tabellen an; Migrations-Services lockern die Adress-Constraints und setzen Bestandskunden auf `BESTAETIGT`/legacy.
2. Caddy-Regel für `/bestaetigen` ausrollen (gleicher Deploy).
3. Rollback: vorheriges Image starten. Neue Spalten und Tabellen bleiben ungenutzt; gelockerte Constraints schaden dem alten Stand nicht. Bereits gelöschte Kunden sind nicht wiederherstellbar (gewollt).

## Open Questions

- Firmenbestätigung zum Reminder und zur Teil-Löschung (A-01) steht aus; Rückfall wäre: nach 14 Tagen sofort `GELOESCHT`, Reminder-Funktion entfällt.
- Wortlaut der Datenschutzinformation in der DOI-Mail: Zusammenfassung aus dem Firmentext oder fester Kurztext mit Link? Bis zur Klärung fester Kurztext mit Link auf die Bestätigungsseite, die den vollständigen Firmentext zeigt.
