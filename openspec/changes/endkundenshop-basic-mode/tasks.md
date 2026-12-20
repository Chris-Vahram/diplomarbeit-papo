## 1. Rechte-Modell (essenziell)

- [x] 1.1 `ShopPermissionPoint` mit Werttypen und Feldzuordnung; Test auf nicht zugeordnete Felder
- [x] 1.2 `permissions` in `ShopSettings` mit Validierung, Advanced als Rückfall, Preset-Ableitung
- [x] 1.3 Stabile `key`s in Vorlagenblöcken und beim Anwenden von Vorlagen übernehmen

## 2. Auflösung und Durchsetzung (essenziell)

- [x] 2.1 `ShopResolver` für atomare Punkte, gesperrte Struktur per `key`, Seitenmaximum, Platzhalter
- [x] 2.2 Resolver in öffentlicher API, Builder-Vorschau und Prüfansicht einsetzen
- [x] 2.3 Entwurfsspeichern über Diff prüfen und gesperrte Änderungen ganz ablehnen; fehlende Vorlagenblöcke materialisieren
- [x] 2.4 `ShopPermissionPolicy` mit Matrix statt Zwischenlösung
- [x] 2.5 Platzhalter validieren (unbekannte ablehnen) und aus Stammdaten füllen
- [x] 2.6 Design-Assistent: Befunde nur aus Firmenwerten als Tipp, nicht blockierend

## 3. Einstellungsseite (essenziell)

- [x] 3.1 Endpunkte lesen/speichern mit Kontrastprüfung, Revision, Audit, Anzahl betroffener Shops
- [x] 3.2 Bereich „Anpassungen durch Partner“: Presets mit Bestätigung, Tabelle Schalter/Freigabe/Standard, Spalten-Schalter, „Angepasst“

## 4. Builder (essenziell)

- [x] 4.1 Editierbare Punkte und Feldlisten mit dem Shop laden
- [x] 4.2 Palette/Toolbar, Eigenschaftsfelder, In-Place-Bearbeitung, Design-Tab, Seitenverwaltung, Vorlagen und Einrichtung nur bei Recht anzeigen
- [x] 4.3 Hinweissatz bei ausgeblendeten Elementen; Miniaturen ohne Editierbares ausblenden
- [x] 4.4 „Mein Webshop“ ohne Builder, mit Vorschau und Einreichen, wenn nichts editierbar ist

## 5. Tests und Abschluss

- [x] 5.1 Backend-Tests: Presets/Ableitung, Durchsetzung (manipulierte Anfrage), Sperren/Entsperren ohne Verlust, Platzhalter, Seitenmaximum, Einstufung für Prüfung, Mandantentrennung
- [x] 5.2 Playwright: Basic-Builder zeigt nur Texte/Artikel/Ansprechpartner; Advanced unverändert
- [x] 5.3 Seed: je eine Demo-Firma Basic und Advanced
- [ ] 5.4 `openspec validate --strict`, `git diff --check`, Qualitätsreview (`partnerportal-quality`)
