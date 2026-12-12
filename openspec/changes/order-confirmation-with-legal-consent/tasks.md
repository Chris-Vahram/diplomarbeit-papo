## 1. Rechtstext-Versionen

- [ ] 1.1 Tests zuerst: Speichern eines geänderten Rechtstexts legt eine Fassung an, alte bleibt unverändert; erneutes Speichern desselben Texts legt nichts an; Start-Migration legt aktuelle Texte aller Firmen an (idempotent); fehlender Text legt nichts an.
- [ ] 1.2 Entität `LegalTextVersion` (`kind`, `version`, `text`, `firstSeenAt`, eindeutig auf `kind`+`version`), Dienst „insert if absent“ in `LegalVersions`-Nähe, Aufruf in `CompanyProfileService` und bei der DOI-Zustimmung, Migrations-Service beim Start (D5). 1.1 grün.
- [ ] 1.3 Tests zuerst: `GET /api/public/legal-texts/{kind}/{version}` liefert Fassung mit Datum ohne Login; unbekannt → 404; `PLATZHALTER` → Platzhalter-Kennzeichen; Rate-Limit greift; Shop-Kill-Switch ohne Einfluss.
- [ ] 1.4 Öffentliche Resource mit `@PublicShopEndpoint`, Permission-Pfad `policy=permit` (D6). 1.3 grün.
- [ ] 1.5 Statische Seite `rechtstexte.html` (Art, „Fassung vom …“, escaped Markdown, Drucken/Als PDF speichern, Herunterladen als `.txt`, Druck-CSS, Platzhalter- und Nicht-gefunden-Text); Rewrite `/rechtstexte/*` in `deploy/caddy/Caddyfile` (mit `noindex`, `no-referrer`) und `tools/dev_frontend_server.py`.

## 2. Bestätigung im Backend

- [ ] 2.1 Tests zuerst: Partner- und Firmenbestellung ohne `confirmation` oder mit einem fehlenden Häkchen → 400, keine Bestellung/Provision/Mail/Protokoll (T-25); abweichende AGB- oder Widerrufsversion → 409, nichts gespeichert; vollständige Bestätigung → genau ein Protokoll mit Rolle, Login, Zeitpunkt, drei Häkchen, drei Versionen; fehlgeschlagene Bestellung nach gültiger Bestätigung hinterlässt kein Protokoll; Platzhalter → Version `PLATZHALTER`; Shop-Bestellung ohne Protokoll, aber mit Versionen am Auftrag.
- [ ] 2.2 Konstante `ORDER_NOTICE_TEXT_VERSION` und Texte (Hinweis, drei Checkboxen) in `LegalVersions`; `OrderConfirmationRequest`; Felder in `OrderRequest`/`CompanyOrderRequest`; Prüfung und Versionsabgleich in `OrderService.createForPartner` mit Rolle und Login aus beiden Resources (D1, D2).
- [ ] 2.3 Entität `OrderConfirmation` (D3), `Order.termsVersion`/`withdrawalVersion` in `createOrder` für alle Herkünfte setzen (D4); Fassungen bei Zustimmung ablegen. 2.1 grün.
- [ ] 2.4 Gemeinsame Testhilfe für vollständige Bestätigung; alle bestehenden Tests, die Portal-Bestellungen per API anlegen, umstellen. Gesamte Backend-Suite grün (`-Dquarkus.http.test-port=8091`).
- [ ] 2.5 Tests zuerst, dann umsetzen: `GET /api/order-confirmation-texts` für `partner` und `company` (Texte, Versionen, Platzhalter-Kennzeichen, Firma aus Login) (D7); `OrderDto.confirmation` nur in Firmen-Antworten, Partner-Antworten ohne Feld (D8).

## 3. Mails

- [ ] 3.1 Tests zuerst: Kundenbestätigung (Portal und Shop) enthält „Rechtstexte zu Ihrer Bestellung“ mit Links auf die am Auftrag gespeicherten Versionen, auch nach späterer AGB-Änderung; Platzhalter-Hinweis bei `PLATZHALTER`; Partner-Mail enthält Bestätigungssatz mit Datum/Uhrzeit (Partner- und Firmenvariante); keine Pflichtenheft-Verweise.
- [ ] 3.2 `OrderEmailContent` erweitern, Basis-URL wie beim DOI-Link (D10). 3.1 grün.

## 4. Frontend

- [ ] 4.1 Übersicht im Partner-Wizard: „Rechnungs- und Lieferadresse“, Warenkorb, Hinweistext, drei Checkboxen mit Links auf `/rechtstexte/...`, Platzhalter-Hinweis, Button erst nach drei Häkchen aktiv, Häkchen beim Zurückgehen zurücksetzen, 409 behandeln (Texte neu laden, Häkchen 2/3 zurück, Warenkorb bleibt).
- [ ] 4.2 Firmen-Modal „Bestellung manuell anlegen“: Adresse und Warenkorb vor denselben drei Checkboxen, gleiche Sperr- und 409-Logik.
- [ ] 4.3 Firmen-Bestelldetail (`lib/order-details.js`): Zeile „Bestätigt am … durch …“ mit verlinkten Versionen, „Keine Bestätigung (vor Einführung)“ für alte Portal-Bestellungen, nichts bei Shop-Bestellungen.
- [ ] 4.4 Playwright Desktop/Mobile: Bestellung mit allen Häkchen, Versuch ohne Häkchen, Firmenbestellung, Rechtstext-Seite aus Mail-Link (Mailpit), Drucken/Herunterladen; `node --check` für geänderte JS-Dateien.

## 5. Dokumentation und Abschluss

- [ ] 5.1 `Documentation/Abweichungen_Pflichtenheft.md`: A-07 (Sie-Form, Wortlaut Checkboxen 2 und 3) und A-08 (Link statt Anhang/dauerhafter Datenträger, DOI-Versionen vor Einführung ohne Link) mit Rückfragen an die Firma.
- [ ] 5.2 `Specification/AUFGABENPLAN_2026-12.md` (1T Status), Checkliste „Vor echten Daten“ im Handoff (echte AGB/Widerrufsbelehrung hinterlegen), FSD-Abschnitt Bestellabschluss nachziehen.
- [ ] 5.3 Qualitätsprüfung (`partnerportal-quality`), `openspec validate --strict`, `git diff --check`; Change archivieren.
