## 1. Backend

- [x] 1.1 `PartnerTradeProofSource` enum, nullable `companyuploadversion` column, DTO field `uploadedBy` derived from it (D3).
- [x] 1.2 `PartnerTradeProofService.replace` with uploader and version guard (D1, D2); partner path unchanged.
- [x] 1.3 Company `POST /api/company/partners/{partnerId}/trade-proof` multipart; shared parsing helper (D5); version-pinned company download (D6).
- [x] 1.4 Tests: first upload, replacement, stale version 409, missing precondition 400, empty slot taken 409, two company writers, invalid file keeps proof, other company 404 with its proof unchanged, inactive partner, partner role 403, partner sees `COMPANY`, partner replacement → `PARTNER`, legacy null → `PARTNER`, pinned download 409.

## 2. Frontend

- [x] 2.1 Company proof dialog with upload/replace form, uploader/date metadata, session isolation and pinned download (D7).
- [x] 2.2 Partner profile status text shows company upload.
- [x] 2.3 Browser check 1280 px and 390 px with `company-demo` and `partner-demo`, including close and reopen for another partner.
  Ergebnis 10.12.2026: Datei für Partner 1 gewählt, Dialog geschlossen, Partner 2 geöffnet → Dateifeld leer; Upload für
  Partner 2 und `partner-demo` ok, Metadaten „Hochgeladen … von der Firma“, versionsgebundener Download ok;
  `partner-demo` sieht „Prüfung ausstehend. (von der Firma hochgeladen)“; kein horizontaler Überlauf bei 390 px.

## 3. Release

- [x] 3.1 Rehearsal (Migration Plan 1) on local PostgreSQL; record result here.
  Ergebnis 10.12.2026 (Prod-Profil `update`, `SEED_DEMO_DATA=true`, `main`-JAR = `34be76d`, Code gleich `origin/main`):
  `main` legt Schema an, 2 Partner-Nachweise per SQL → neues JAR ergänzt `companyuploadversion` (beide `NULL` → Partner);
  Firmen-Nachweis für Partner 3 (Version = `companyuploadversion`) → Neustart ohne Fehler → `main`-JAR startet mit
  der Spalte ohne Fehler; Ersatz durch alten Code (neue Version, Spalte unberührt) → neues JAR: alle drei „Partner“,
  keine falsche Zuordnung. Kein ERROR in 5 Startprotokollen. Firmen-Upload über die API ist durch
  `CompanyTradeProofUploadTest` und den Browser-Check abgedeckt, nicht Teil der Probe.
- [x] 3.3 Codex code review (10.12.2026) eingearbeitet: versionsgebundener Download liest Version und Datei unter
  gemeinsamer Sperre der Partnerzeile (kein Ersatz dazwischen); Dialog leert Metadaten je Sitzung, `[hidden]` gilt im
  ganzen Nachweisdialog, Partnername steht im Dialog; Prüfung/Upload-Sperren und Folgeaktionen sind an die
  Dialogsitzung gebunden, Schließen beendet die Sitzung. Browser: Partner mit Nachweis → Partner ohne Nachweis zeigt
  keine alten Metadaten. Offen gelassen: Download einer älteren Sitzung wird nach Partnerwechsel noch gespeichert
  (es ist die angeforderte Datei des ersten Partners); echter Parallel-Test gleicher Version nicht automatisiert
  (Serialisierung über dieselbe Zeilensperre wie bisher).
- [x] 3.2 `docs/DEPLOYMENT.md` rollback note; deviation list checked; spec validated.
