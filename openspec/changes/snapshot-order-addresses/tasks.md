## 1. Backend — snapshot and zone

- [x] 1.1 `PriceZone`; `Order` snapshot fields with `billing_*`/`shipping_*` columns, `priceZone`, `snapshotCustomer(Kunde)`, display-name/contact-line helpers shared with `Kunde` (design D1). Unit tests: private and company customer, with and without delivery address.
- [x] 1.2 `OrderItem.snapshot(product, zone)` with DE values and derived DE gross; `OrderService` zone selection, country block and DE availability check for partner and company manual orders; shop orders zone AT (D3). REST tests: AT customer, DE delivery country (9.50/19 % → 11.31), article without DE zone → 409 and nothing stored, country "Ö" → 409, shop order with "Deutschland" → zone AT.
- [x] 1.3 Readers on the snapshot: `OrderDto` customer snapshot, `OrderEmailContent`, `CsvExportService`, shop confirmation/account DTOs (D2). Test: edit customer after order → detail DTO, mail content and CSV unchanged.
- [x] 1.4 Partner catalog DTO `grossPriceDe`; test for article with and without DE zone.

## 2. Migration

- [x] 2.1 `OrderCustomerSnapshotMigrationService` (D5); test: legacy orders get snapshot and zone AT, customer with delivery address → shipping from delivery, customer without address → empty, totals and commission unchanged, second run after customer edit changes nothing.
- [x] 2.2 Rehearsal (design Migration Plan 2) on local PostgreSQL; record results here. `./mvnw test -Dquarkus.http.test-port=8091` green.
  Ergebnis 15.12.2026 (Prod-Profil `update`, eigene DB, `main` = `6bd3929` mit Demo-Seed): 21 Bestellungen
  Σ 3931,20 / netto 3276,00, Provisionen Σ 317,98. Vorher eingefügt: Kunde 1 (4 Bestellungen) mit Lieferadresse
  München/DE, Kunde 8 (3 Bestellungen) ohne Adresse. Nach Start der neuen Version: alle 21 Zone `AT`, keine ohne Zone;
  Name, Typ, Rechnungs- und Lieferadresse stimmen bei allen Bestellungen mit Adresse mit dem Kunden überein
  (0 Abweichungen); Kunde 1 → Rechnung Linz, Lieferung München; Kunde 8 → Adressen leer. Summen und Provisionen
  unverändert. Kunde 2 danach umbenannt und nach Steyr verlegt, zweiter Start: Prüfsumme der Tabelle `orders`
  identisch, Bestellungen zeigen weiter „Berger/Linz“. Rollback: alte Version startet auf dem migrierten Schema ohne
  Fehler. Volle Testsuite 450/450 grün.

## 3. Frontend

- [x] 3.1 Wizard: zone from selected customer, catalog/cart/commission preview with zone prices, „Preise für Deutschland“, „Kein Preis für Deutschland“, blocked „Weiter“ for flagged lines, customer „Land fehlt“ not orderable. Same for company manual order.
- [x] 3.2 Order details, printed document, company order list, partner order list and dashboard read the snapshot; „Adresse nicht gespeichert“ for empty snapshots. Browser check at 1280 px and 390 px: DE customer order end to end as `partner-demo`, then edit the customer and confirm the old order is unchanged.
  Ergebnis 15.12.2026 (lokal, Playwright, `partner-demo`/`company-demo`), 1280 px und 390 px: Max Müller
  (Lieferadresse Passau/DE) → „Preise für Deutschland“, Schutzhelm „Kein Preis für Deutschland“ und nicht
  bestellbar; Bestellung Zone `DE`, Gesamtwert 89,15 € und Provision 7,49 € gleich der Vorschau. Wechsel von
  Fischer (AT) mit Schutzhelm zu Müller: Zeile markiert, Summe ohne sie, „Weiter“ gesperrt. Kunde danach in
  „Müller-Neu“/Regensburg geändert: alte Bestellung zeigt weiter Max Müller/Passau, neue Bestellung die neuen
  Daten. Firmen-Bestellung: gleiche Kennzeichnung in Zeile, Vorschlagsliste und Zusammenfassung, Absenden durch
  Formularprüfung blockiert. Keine Skriptfehler.

## 4. Documentation and completion

- [x] 4.1 `Documentation/Abweichungen_Pflichtenheft.md`: A-04 updated (zone by delivery country, question billing vs. delivery, commission on DE value), new entry for the backfill limit; `docs/DATA_MODEL.md`; task plan 2T.b status.
- [x] 4.2 `partnerportal-quality` review and `git diff --check`; fix findings.

## 5. Shop country selection (added after code review, D6)

- [x] 5.1 Backend: `ShopOrderService` and `ShopCustomerService` accept only `AT`/`DE` (400 „Bitte ein gültiges Land wählen.“); `requireOrderable` checks the country for shop customers too; `CustomerMasterDataMigrationService` converts unambiguous shop customer and shop account countries. Tests: checkout with `DE` → stored `DE`, zone `AT`; "Schweiz" → 400, nothing stored; profile with "Schweiz" → 400; migration converts "Deutschland" of a shop customer and an account; portal order for a shop customer with "Ö" → 409.
- [x] 5.2 Frontend: country select in `shop-checkout.js` and `shop-account-page.js`, prefilled from profile; browser check at 1280 px and 390 px: guest checkout with „Deutschland“.
  Ergebnis 15.12.2026 (lokal, Playwright, Shop `huemer-gmbh`), 1280 px und 390 px: Auswahl „Österreich“
  (vorgewählt) und „Deutschland“; Gastbestellung mit München/„Deutschland“ → Bestätigung zeigt „Deutschland“,
  Bestellung Herkunft Shop, Zone `AT`, Adresse mit Land `DE`. Keine Skriptfehler. Volle Testsuite 452/452 grün.
- [x] 5.3 Docs: A-09 (shop countries AT/DE, question other countries also for the shop), A-04 note removed; `partnerportal-quality` and `git diff --check`.

