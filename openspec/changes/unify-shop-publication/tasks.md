## 1. Datenmodell (essenziell)

- [x] 1.1 Entität `ShopSnapshot` (LIVE/PREVIOUS, JSON, createdAt, createdBy) mit Unique-Constraint je Shop und Art anlegen
- [x] 1.2 Published-/Previous-Spalten aus `ShopPage` und `ShopTheme` entfernen, `PartnerShop.draftRevision` ergänzen
- [x] 1.3 Snapshot-Assembler: Entwurf (Theme + Seiten inkl. Metadaten) zu normalisiertem JSON zusammensetzen
- [x] 1.4 `ShopPageBootstrap` und `DemoDataSeeder` auf Entwurf + ersten LIVE-Snapshot umstellen

## 2. Veröffentlichung im Backend (essenziell)

- [x] 2.1 `draftRevision` bei jeder Entwurfsänderung (Inhalt, Metadaten, Anlegen, Löschen, Sortieren, Theme) erhöhen
- [x] 2.2 `POST /api/partner/shop/publish` mit Revisionsprüfung, Gesamtvalidierung (Limits, Segmente, Links, Schema, Blocker) und Snapshot-Rotation in einer Transaktion
- [x] 2.3 `POST /api/partner/shop/restore`: vorherigen Snapshot in den Entwurf laden
- [x] 2.4 Alte Endpunkte für Seiten-Publish/-Unpublish/-Restore und Theme-Publish entfernen
- [x] 2.5 Änderungsanzeige (Entwurf ≠ LIVE) im Shop-DTO liefern
- [x] 2.6 Online/Offline freier Seiten und Link-Regel auf den Entwurf umstellen

## 3. Öffentlicher Shop und Bilder (essenziell)

- [x] 3.1 Öffentliche API liest Theme, Navigation, Seiten und Segment-Auflösung nur aus dem LIVE-Snapshot
- [x] 3.2 Bildnutzung und Löschsperre über Entwurf + LIVE + PREVIOUS; Auslieferung nur bei Nutzung im LIVE-Snapshot

## 4. Builder und „Mein Webshop“ (essenziell)

- [ ] 4.1 Eine Veröffentlichen-Leiste „Shop veröffentlichen“ mit Warnungsdialog gruppiert nach Seiten
- [ ] 4.2 Design-Tab ohne eigenes Veröffentlichen, Texte anpassen
- [ ] 4.3 Seitenverwaltung: Online/Offline als Entwurf, Seitenstatus-Badges entfernen
- [ ] 4.4 „Vorherigen Stand laden“ mit Bestätigung
- [ ] 4.5 Änderungsanzeige auf „Mein Webshop“ und im Builder; Einrichtungsdialog schreibt nur Entwurf

## 5. Tests und Abschluss

- [x] 5.1 Backend-Tests: Veröffentlichung, Revisionskonflikt, Unveränderlichkeit, Restore, Limits/Links, Blocker, Bilder, öffentliche API
- [x] 5.2 Bestehende Shop-Tests an das neue Modell anpassen
- [ ] 5.3 Playwright-Durchlauf Builder Desktop: bearbeiten → veröffentlichen → öffentlich prüfen
- [ ] 5.4 `openspec validate --strict`, `git diff --check`, Qualitätsreview (`partnerportal-quality`)
