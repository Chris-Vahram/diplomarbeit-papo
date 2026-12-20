## 1. Backend (essenziell)

- [x] 1.1 Freischaltungsfelder an `PartnerShop`, Status `NOT_ENABLED` als erste Prüfung in `ShopStatus`/`PartnerShopService`
- [x] 1.2 Lazy-Anlage entfernen; Partner-Shop-Endpunkte antworten ohne Freischaltung mit 403
- [x] 1.3 Firma: Einzel-Freischaltung mit bestätigter Kennung, Zurücknehmen (behält Daten, setzt Freigabe zurück), erneutes Freischalten
- [x] 1.4 Firma: Sammel-Freischaltung mit automatischer Kennung, Kollisionen im Stapel, Ergebnisliste mit Gründen
- [x] 1.5 Übersichtsabfrage liefert `NOT_ENABLED` für Partner ohne Datensatz; öffentliche API behandelt zurückgenommene Shops als nicht erreichbar
- [x] 1.6 Seed: freigeschaltete Demo-Shops und mindestens ein nicht freigeschalteter Partner

## 2. Frontend (essenziell)

- [x] 2.1 „Webshop“-Dialog: Freischalten mit Kennungsbestätigung, Zurücknehmen mit Bestätigung
- [x] 2.2 Partnertabelle: Mehrfachauswahl, „alle auswählen“ (gefiltert), Sammelaktion mit Bestätigung und Ergebnis
- [x] 2.3 Status „Nicht freigeschaltet“ in Grau an allen Stellen
- [x] 2.4 Partner-Navigation und Router-Weiterleitung abhängig von der Freischaltung

## 3. Tests und Abschluss

- [x] 3.1 Backend-Tests: keine Anlage ohne Freischaltung, 403 für Partner, Einzel/Sammel, Kollision, Zurücknehmen/erneut, Mandantentrennung
- [x] 3.2 Playwright: Firma schaltet frei → Partner sieht „Mein Webshop“; Zurücknehmen → Einträge weg
- [x] 3.3 `openspec validate --strict`, `git diff --check`, Qualitätsreview (`partnerportal-quality`)
