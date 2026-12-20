## 1. Diff und Einstufung (essenziell)

- [x] 1.1 `ShopDiff` über normalisierte Snapshots (Seiten, Metadaten, Blöcke per UUID, Felder, Theme) mit deutschen Beschriftungen
- [x] 1.2 `ShopPermissionPolicy` mit Zwischenlösung „kein Punkt → Prüfung nötig“
- [x] 1.3 Unit-Tests Diff: hinzugefügt/entfernt/verschoben/geändert, Seiten-Metadaten, Theme

## 2. Einreichung und Prüfung im Backend (essenziell)

- [x] 2.1 `SUBMITTED` in `ShopSnapshot`, `ShopReviewCycle`, `ShopReviewEvent`
- [x] 2.2 Publish entscheidet direkt/einreichen; Ersetzen bei offener Einreichung; Vollprüfung für nie freigegeben und nach Sperre
- [x] 2.3 `publish-preview` (Diff + erwartetes Ergebnis) und Zurückziehen
- [x] 2.4 Firmen-Endpunkte: Liste, Detail, Freigeben (Rotation, Freigabe, Rechtstext-Sperre), Ablehnen mit Grund
- [x] 2.5 Freigabe ohne Einreichung entfernen; Statusberechnung „In Bearbeitung“/„In Prüfung“ + Marker; Zähler in der Übersicht
- [x] 2.6 Historie je Shop im „Webshop“-Dialog liefern

## 3. Einstellungen und Erinnerungen (essenziell)

- [x] 3.1 `ShopSettings` je Firma mit Revision und Audit; Endpunkte nur für die Firma
- [x] 3.2 `WorkingDays` mit österreichischen Feiertagen und Osterberechnung, Tests über mehrere Jahre
- [x] 3.3 `ShopReviewReminderJob`: Frist ab erster Einreichung, Wiederholung, eine Mail je Firma, idempotent je Tag
- [x] 3.4 Mailtext Deutsch, ohne Spec-Verweise, Link auf „Shop-Prüfungen“

## 4. Frontend (essenziell)

- [x] 4.1 Builder: Knopf „Zur Prüfung einreichen“/„Shop veröffentlichen“, Änderungslisten-Dialog, Status und Zurückziehen
- [x] 4.2 „Mein Webshop“: Status, Einreichungszeitpunkt, Ablehnungsgrund mit Änderungen
- [x] 4.3 Seite „Shop-Prüfungen“ mit Liste und Zähler in der Navigation
- [x] 4.4 Prüfansicht: Vorher/Nachher-Umschalter mit Positionserhalt, Computer/Handy, Änderungsliste mit Sprung und Markierung, Hinweis auf geänderte Einstellungen
- [x] 4.5 Seite „Shop-Einstellungen“ mit Bereich Erinnerungen
- [x] 4.6 „Webshop“-Dialog: Freigabe-Aktion durch Verweis auf Prüfung ersetzen, Historie anzeigen

## 5. Tests und Abschluss

- [x] 5.1 Backend-Tests: Einstufung, gemischte Änderung, Ersetzen, Zurückziehen, Vollprüfung, Freigabe/Ablehnung, Mandantentrennung, Audit
- [x] 5.2 Tests Erinnerung: Frist, Feiertag, Wiederholung, Sammelmail, aus/ohne Adresse
- [x] 5.3 Playwright: einreichen → prüfen → freigeben; ablehnen → Partner sieht Grund
- [x] 5.4 `openspec validate --strict`, `git diff --check`, Qualitätsreview (`partnerportal-quality`)
