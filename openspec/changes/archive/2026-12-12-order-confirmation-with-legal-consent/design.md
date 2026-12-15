## Context

Eine Portal-Bestellung entsteht über `OrderService.createForPartner` (Partner: `POST /api/partner/orders`; Firma: `POST /api/company/orders` → `createForPartnerId` → `createForPartner`). Beide nutzen `createOrder`, das auch Shop-Bestellungen (`ShopOrderService`, `OrderOrigin.SHOP`) anlegt. Die DOI-Sperre (`requireOrderable`) gilt bereits für beide Portal-Wege.

Vorhandene Bausteine:
- `doi/LegalVersions`: Versionskonstante für den Ermächtigungstext, Versionskennung der Firmentexte als gekürzter SHA-256 (12 Hex-Zeichen) bzw. `PLATZHALTER` (DOI-Design D5). Die Texte selbst werden heute nicht versioniert gespeichert.
- `CustomerAuthorization`: Protokoll mit einfachen IDs statt Fremdschlüsseln, ohne Personendaten.
- `CustomerConsentTextsDto` unter `GET /api/partner/customers/consent-texts` (nur Rolle `partner`).
- Mail-Outbox `OrderEmail` (`ORDER_CONFIRMATION` an den Endkunden, `ORDER_NOTICE_PARTNER` an den Partner). Der Mailtext wird erst beim Senden aus dem aktuellen Datenstand gebaut (`OrderEmailContent.build`).
- Rechtstexte in `CompanyProfile` (`legalAgb`, `legalWiderruf`, `legalDatenschutz`), gepflegt über `CompanyProfileService`, eingeschränktes Markdown.
- Öffentliche statische Seiten mit Caddy-Rewrite (`/bestaetigen`), öffentliche Endpunkte mit Rate-Limit über `@PublicShopEndpoint` (`PublicDoiResource`).

Fachliche Grundlage: Pflichtenheft §7.2 Schritt 9, §7.2.1, BR-36, T-25; Test- und Änderungsliste Punkt 6. Entscheidungen aus der Erkundung mit Tobias am 12.12.2026.

## Goals / Non-Goals

**Goals:**
- Keine Portal-Bestellung ohne vollständige Bestätigung, serverseitig erzwungen, auf beiden Bestellwegen.
- Nachweisbar, welcher Text in welcher Fassung bestätigt wurde, und dass der Endkunde genau diese Fassung abrufen kann.
- Wiederverwendung von `LegalVersions`, Outbox und öffentlichem Seitenmuster.

**Non-Goals:**
- Auftragsstatus `ENTWURF`/`DOI_WARTET`, gespeicherte Warenkörbe.
- Getrennte Rechnungs- und Lieferadresse (kommt mit 2T).
- PDF-Erzeugung oder Mail-Anhänge.
- Protokoll abgelehnter Versuche.
- Änderung des Shop-Checkouts (das bestehende AGB-Häkchen bleibt).

## Decisions

### D1 — Bestätigungsobjekt im Bestell-Request
`OrderRequest` und `CompanyOrderRequest` bekommen ein Feld `confirmation`:
`{ foreignAddress: bool, withdrawal: bool, terms: bool, termsVersion: string, withdrawalVersion: string }`.
`OrderService.createForPartner` bekommt die bestätigende Rolle und den Login mitgegeben und prüft nach der DOI-Sperre: alle drei Booleans `true`, sonst 400 „Bitte alle drei Bestätigungen setzen.“. Die Prüfung liegt im Service (wie DOI D11), damit beide Wege sie teilen. Der Shop-Pfad ruft `createOrder` direkt auf und ist nicht betroffen.
- *Alternative:* eigener Endpunkt „Bestätigung erteilen“ vor dem Absenden. Verworfen: zwei Requests, Zustand zwischen ihnen, und das Pflichtenheft verlangt die Zuordnung zum konkreten Auftrag.

### D2 — Versionsabgleich statt nachträglicher Berechnung
Der Client sendet die Versionen von AGB und Widerrufsbelehrung, die er angezeigt hat. Der Server berechnet die aktuellen Versionen; weicht eine ab, antwortet er mit 409 „Die Rechtstexte wurden geändert, bitte neu bestätigen.“ und speichert nichts. Der Wizard lädt die Texte dann neu und setzt die Häkchen 2 und 3 zurück.
- *Alternative:* Version nur serverseitig zum Absendezeitpunkt berechnen (wie DOI). Verworfen, weil dann eine Fassung protokolliert werden könnte, die der Partner nie gesehen hat.
- Die Hinweistext-Version ist eine Code-Konstante (`ORDER_NOTICE_TEXT_VERSION`); sie umfasst Hinweistext und alle drei Checkbox-Texte und wird nicht abgeglichen (ändert sich nur mit einem Deploy).

### D3 — Protokolltabelle `order_confirmation`
Spalten: `orderId`, `partnerId`, `kundeId`, `companyId` (einfache IDs, kein FK, Muster `CustomerAuthorization`), `actorRole` (`PARTNER`, `COMPANY`), `loginSubject`, `confirmedAt`, `foreignAddressConfirmed`, `withdrawalConfirmed`, `termsConfirmed`, `noticeTextVersion`, `termsVersion`, `withdrawalVersion`. Unique auf `orderId`. Geschrieben in derselben Transaktion wie Bestellung und Provision; ein Rollback hinterlässt kein Protokoll. Die drei Booleans sind bei gespeicherten Zeilen immer `true`; sie werden trotzdem gespeichert, weil das Pflichtenheft den Status der drei Checkboxen verlangt.

### D4 — Rechtstext-Versionen am Auftrag
`Order` bekommt `termsVersion` und `withdrawalVersion` (nullable). Sie werden in `createOrder` für alle Herkünfte gesetzt (Portal: die bestätigten; Shop: die aktuellen). Die Kundenmail baut ihre Links aus diesen Feldern, nicht aus dem aktuellen Firmenprofil, weil der Mailtext erst beim Senden entsteht. Altbestellungen haben `null`; ihre Mails sind längst versendet.
- *Alternative:* Versionen nur im Protokoll. Verworfen, weil Shop-Bestellungen kein Protokoll haben und die Mail dann zwei Quellen bräuchte.

### D5 — Versionsablage `legal_text_version`
Spalten: `kind` (`AGB`, `WIDERRUF`, `DATENSCHUTZ`), `version` (12 Hex-Zeichen wie `LegalVersions.of`), `text`, `firstSeenAt`; eindeutig auf (`kind`, `version`). Einträge werden nur angelegt, nie geändert oder gelöscht („insert if absent“):
1. beim Speichern des Firmenprofils für jeden geänderten Rechtstext,
2. bei jeder Zustimmung (Bestellung, Endkunden-Anlage) als Absicherung,
3. einmalig beim Start für die aktuellen Texte aller Firmen (Migrations-Service, idempotent).
Die Version bleibt ein Hash über den Text allein (kompatibel mit bestehenden DOI-Protokollen). Haben zwei Firmen wörtlich denselben Text, teilen sie sich einen Eintrag; der Inhalt ist identisch, daher zeigt die Seite keinen Firmennamen aus der Tabelle. DOI-Versionen, deren Text vor Einführung schon ersetzt war, bleiben ohne Eintrag (A-08).
- *Alternative:* Schlüssel aus Firma + Art + Text. Verworfen: würde bestehende DOI-Versionen ungültig machen und bringt fachlich nichts.

### D6 — Öffentliche Rechtstext-Seite statt Anhang
Link-Form: `https://<host>/rechtstexte/agb/<version>` bzw. `/rechtstexte/widerruf/<version>`. Caddy und `tools/dev_frontend_server.py` schreiben `/rechtstexte/*` auf `rechtstexte.html` um. Die Seite liest Art und Version aus dem Pfad und ruft `GET /api/public/legal-texts/{kind}/{version}` auf (`@PublicShopEndpoint`, Rate-Limit; Permission-Pfad `policy=permit`, unabhängig vom Shop-Kill-Switch). Unbekannte Kombination → 404 mit neutralem Text. Anzeige: Art, „Fassung vom <firstSeenAt>“, Text (eingeschränktes Markdown, escaped wie im Shop), Buttons „Drucken / Als PDF speichern“ (`window.print()`, Druck-CSS) und „Herunterladen“ (Text als `.txt`). Version `PLATZHALTER` liefert den Platzhalter-Hinweis (D9).
- Die Texte sind ohnehin öffentlich (Shop); der Hash verrät nichts. `noindex` und `no-referrer` wie bei `/bestaetigen`.
- *Alternative:* Anhang (Text/PDF). Von Tobias verworfen zugunsten des Links; rechtlicher Vorbehalt (dauerhafter Datenträger) als A-08 dokumentiert. Ein Anhang lässt sich später ohne Datenmodelländerung ergänzen, weil die Fassung über die Version auffindbar ist.

### D7 — Bestätigungstexte für beide Rollen
Neuer Endpunkt `GET /api/order-confirmation-texts` (Rollen `partner` und `company`, Firma aus dem Login): Hinweistext, drei Checkbox-Texte, `noticeTextVersion`, aktuelle AGB- und Widerrufstexte samt Versionen und Platzhalter-Kennzeichen. Die Texte stehen im Code (`LegalVersions`), das Frontend zeigt sie wörtlich an; so gibt es nur eine Quelle für Wortlaut und Version.

### D8 — Anzeige für die Firma
`OrderDto` bekommt ein optionales Feld `confirmation` (Zeitpunkt, Rolle, Login-Anzeigename bzw. -Subject, drei Versionen), nur in Firmen-Antworten gefüllt. Die gemeinsame Detailansicht (`lib/order-details.js`) zeigt es, wenn vorhanden: „Bestätigt am 12.12.2026 14:03 durch Partner (Login …) · AGB-Fassung … · Widerruf-Fassung …“; fehlt es bei Portal-Bestellungen: „Keine Bestätigung (vor Einführung)“; Shop-Bestellungen zeigen nichts. Keine Pflichtenheft-Verweise in Betriebstexten.

### D9 — Platzhalter-Hinweis statt Sperre
Ist AGB oder Widerrufsbelehrung nicht gepflegt, zeigen Übersicht, Firmen-Modal, Rechtstext-Seite und Kundenmail: „Platzhalter – kein gültiger Rechtstext. Testbetrieb: Es wird keine echte Bestellung ausgelöst.“ Bestellungen bleiben möglich (Demo-Betrieb). Vor echten Daten müssen echte Texte hinterlegt sein (Checkliste).

### D10 — Mails
- `ORDER_CONFIRMATION` (Portal und Shop): Abschnitt „Rechtstexte zu Ihrer Bestellung“ mit beiden Links; bei Platzhalter zusätzlich der Hinweis aus D9.
- `ORDER_NOTICE_PARTNER`: Satz „Sie haben am <Datum> um <Uhrzeit> bestätigt, dass Sie im Auftrag des Endkunden bestellen und dieser über Widerrufsbelehrung und AGB informiert wurde.“ Bei Firmenbestellungen: „Die Bestellung wurde von <Firma> in Ihrem Namen erfasst und am … bestätigt.“
- Die Basis-URL für Links kommt aus derselben Konfiguration wie der DOI-Link.

## Risks / Trade-offs

- [Link ist kein sicherer dauerhafter Datenträger (FAGG §7)] → unveränderliche Fassungen, Druck/Download auf der Seite, A-08 mit Rückfrage; Anhang später ohne Modelländerung nachrüstbar.
- [Alle bestehenden API-Clients und Tests ohne `confirmation` brechen] → gemeinsame Testhilfe; das Frontend ist der einzige Client.
- [Firma ändert Rechtstexte, während Partner bestätigen] → 409 und neue Bestätigung (D2).
- [Hash-Kollision über 48 Bit] → praktisch ausgeschlossen bei wenigen Textfassungen; eindeutiger Schlüssel verhindert stilles Überschreiben.
- [Unveränderliche Ablage wächst] → nur bei Textänderungen, vernachlässigbar.
- [Rechtstext-Seite als Missbrauchsziel] → Rate-Limit, nur lesend, keine Personendaten.

## Migration Plan

1. Deploy: Hibernate `update` legt `order_confirmation`, `legal_text_version` und die Spalten an `orders` an. Ein Migrations-Service legt die aktuellen Rechtstexte aller Firmen ab (idempotent).
2. Caddy-Regel für `/rechtstexte/*` im selben Deploy.
3. Rollback: vorheriges Image starten; neue Tabellen und Spalten bleiben ungenutzt. Das alte Frontend sendet kein `confirmation`, funktioniert mit dem alten Backend.

## Open Questions

- Firma: Sie-Form und Wortlaut der Checkboxen 2 und 3 (A-07).
- Firma: Reicht ein Link auf eine unveränderliche Fassung, oder ist ein Anhang nötig (A-08)?
- Sobald Rechnungs- und Lieferadresse getrennt sind (2T), zeigt die Übersicht beide einzeln.
