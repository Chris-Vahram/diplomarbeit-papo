# Technische Dokumentation von PAPO

Stand: 2026-12-26
Revisionsgrundlage: `main` (`56018dd`) nach PR #121. Persönliche Partner-Logins (PR #122) sind entwickelt, aber noch
nicht gemergt und hier nur als solche genannt.

Dieses Kapitel beschreibt den tatsächlich umgesetzten technischen Stand. Der im September 2026 abgeschlossene MVP
(interner Bestellprozess) wurde seither um Mandanten, Webshop, E-Mail-Versand, Double-Opt-in und Karrierestufen
erweitert. Für die Anforderungszuordnung siehe die [Requirements-Traceability-Matrix](REQUIREMENTS_TRACEABILITY.md),
für bewusste Abweichungen vom Pflichtenheft der Firma die
[Abweichungsliste](../Documentation/Abweichungen_Pflichtenheft.md).

## 1. Ziel und Abgrenzung

PAPO ist ein Bestellportal für das partnerbasierte Modell **Unternehmen → Partner → Endkunde**. Es gibt zwei
Bestellwege: Der Partner bestellt im Portal für seine Endkunden, oder der Endkunde bestellt selbst im Webshop des
Partners. Beide Wege führen in dieselbe Bestellabwicklung des Unternehmens.

Der Endkunde hat keinen Zugang zum internen Portal. Im Webshop bestellt er als Gast oder mit einem optionalen
Kundenkonto. Nicht umgesetzt sind eine direkte BMD-Schnittstelle, Online-Zahlung, Provisionsabrechnung und
Auszahlung sowie Gutscheine und Aktionen (Abschnitt 10).

## 2. Systemarchitektur

| Schicht | Umsetzung | Verantwortlichkeit |
|---|---|---|
| Browser | Statisches HTML, CSS und native Web Components in `frontend/src/` | Navigation, Formulare, Tabellen, lokale UI-Zustände |
| REST-Backend | Java 21 mit Quarkus REST, CDI und Hibernate ORM Panache in `backend/src/main/java/` | Validierung, Geschäftsregeln, Rollenprüfung und Datenzugriff |
| Authentifizierung | Keycloak über OIDC; Realm `partnerportal` mit den Rollen `company` und `partner`, eigener Realm `papo-shop` für Endkundenkonten | Login und Rollen-Claims; Fachregeln bleiben im Backend |
| Datenbank | PostgreSQL; Schema-Erzeugung über Hibernate | Persistenz von Unternehmen, Partnern, Nachweisen, Kunden, Artikeln, Bestellungen, Provisionen, Webshops und E-Mail-Outbox |
| Betrieb | Docker Compose, Caddy, CI/CD und eine VM | TLS/Routing, Backend-Container und statisches Frontend |

Das Frontend spricht ausschließlich über die vorhandene `apiFetch`-Schicht mit dem REST-
Backend. Der Router schützt Rollen auf UI-Ebene; jede geschützte REST-Methode prüft die Rolle
zusätzlich serverseitig. Partnerbezogene Abfragen lösen den Partner über `CurrentPartner` aus
dem Login auf. Kunden, Bestellungen und freigeschaltete Artikel werden dadurch partnerbezogen
begrenzt. Die Firma ist der Mandant: Firmenbenutzer werden über `CompanyLogin` und
`CurrentCompany` ihrer Firma zugeordnet; Partner, Artikel, Kategorien und Bilder tragen
`company_id` (NOT NULL), alle Firmenabfragen filtern danach (`add-company-tenancy`).

## 3. Fachliche Module und wichtige Pfade

| Bereich | Backend | Frontend |
|---|---|---|
| Partner | `partner/PartnerResource.java`, `PartnerService.java` | `company-partner-list-page.js`, `partner-profile-page.js` |
| Artikel und Bilder | `product/ProductResource.java`, `ProductService.java`, `ProductImageResource.java` | `company-product-list-page.js`, `partner-product-list-page.js` |
| Kategorien | `category/CategoryResource.java`, `CategoryService.java` | `company-category-list-page.js` |
| Freischaltungen | `enablement/EnablementResource.java`, `PartnerProductResource.java` | Company-Freigabe im Partnerbereich; Artikelliste des Partners |
| Import/Export | `importer/*Resource.java`, `ImportService.java`, `export/*` | `company-import-page.js` |
| Endkunden | `customer/KundeResource.java`, `KundeService.java` | `partner-customer-list-page.js` |
| Bestellungen | `order/OrderResource.java`, `CompanyOrderResource.java`, `OrderService.java` | `partner-order-new-page.js`, Bestelllisten |
| Dashboards | `dashboard/*Resource.java`, `DashboardService.java` | Company-/Partner-Dashboardseiten |
| Karriere und Provision | `career/CareerService.java`, `commission/CommissionService.java`, `LedgerService.java` | `company-career-page.js`, `company-commission-page.js`, `partner-commission-page.js` |
| Double-Opt-in | `doi/CustomerDoiService.java`, `PublicDoiResource.java` | `customer-dialog.js`, `bestaetigen.html` |
| Rechtstexte und Bestätigungen | `legal/LegalTextArchive.java`, `OrderConfirmation.java` | Bestellseiten, `rechtstexte.html` |
| E-Mail | `mail/OutboxDelivery.java`, `OrderEmailService.java`, `CustomerEmailService.java` | Versandstatus in der Bestellansicht |
| Webshop | `shop/PublicShopResource.java`, `ShopEditorService.java`, `ShopReviewService.java`, `ShopSettingsService.java` | `frontend/src/shop/`, `frontend/src/shop-editor/`, `company-shop-review-page.js` |
| Schulung und Einschulung | `training/PartnerTrainingService.java`, `CustomerInstructionService.java` | `company-partner-list-page.js`, `company-instruction-list-page.js`, `partner-instruction-list-page.js` |
| Firmenprofil | `business/CompanyProfileResource.java`, `CompanyProfileService.java` | `company-profile-page.js` |
| Trade Proof | `partner/PartnerTradeProofResource.java`, `CompanyPartnerTradeProofResource.java` | `partner-profile-page.js`, `company-partner-list-page.js` |

## 4. Kernabläufe

### Partner- und Artikelverwaltung

Company-Endpunkte liegen unter `/api/company/...` und sind mit der Rolle `company` geschützt.
Partner werden mit Personen-, Kontakt- und Steuerdaten, Aktivstatus und Karrierestufe verwaltet. Artikel haben eine je
Firma eindeutige Artikelnummer, Nettopreis und Steuersatz für Österreich und optional für Deutschland, PP, QP,
Produktgruppe, Fachbereich, Beschreibung, Verfügbarkeit, Kategorie und ein optionales Bild. Führend ist der
Nettopreis mit vier Nachkommastellen, der Bruttopreis wird daraus berechnet. Kategorien sind eine
eigene Company-Verwaltung und werden in der Artikelverwaltung verwendet.

Partner oder Firma können genau einen aktuellen Trade-Proof mit Registerkennung hochladen oder ersetzen.
Das Backend prüft Größe und Dateiinhalt für PDF/JPEG/PNG, hält die Datei privat und versieht
den Nachweis mit `PENDING`, `ACCEPTED` oder `REJECTED`. Die Firmenprüfung arbeitet auf einer
Versionskennung; ein veralteter Review-Versuch wird abgelehnt. Der Proof-Status ändert den
Partner-Aktivstatus nicht automatisch.

### Freischaltung

Das Unternehmen verwaltet die Zuordnung unter `/api/company/partners/{partnerId}/products`.
Die Partner-Artikelliste unter `/api/partner/products` liefert nur für den angemeldeten Partner
freigeschaltete Artikel. Die serverseitige Einschränkung ist maßgeblich; die UI-Auswahl ist nur
Bedienhilfe.

### Endkunden und Double-Opt-in

Der Partner legt Endkunden als Privatperson oder Firma über `/api/partner/customers` an und bestätigt dabei die
Ermächtigung. Der Endkunde erhält eine E-Mail mit Bestätigungslink und hat 14 Tage Zeit. Ohne Bestätigung lehnt das
Backend jede Bestellung ab. Nach Fristablauf werden die nicht mehr erforderlichen Daten gelöscht; eine Erinnerung mit
sieben weiteren Tagen ist möglich, danach wird der Datensatz endgültig gelöscht. Endkunden des Webshops durchlaufen
kein Double-Opt-in.

### Bestellung für einen Endkunden

Im Bestellwizard wählt der Partner einen bestätigten Kunden, mehrere freigeschaltete Artikel und Mengen. Vor dem
Absenden sind drei Bestätigungen Pflicht (Berechtigung, Widerrufsbelehrung, AGB); Zeitpunkt und Textfassung werden je
Bestellung gespeichert. Das Backend prüft Partnerzugehörigkeit, Freischaltung, Verfügbarkeit, Bestätigungen und
Eingaben erneut. Auch die Firma kann im Namen eines Partners bestellen, und der Partner kann für den eigenen Bedarf
mit Eigenrabatt bestellen.

Positionen speichern Preis, Steuersatz, PP, QP und Produktgruppe als Snapshot, die Bestellung zusätzlich die
Kundendaten. Der Status läuft von `SUBMITTED` über `REVIEWED` zu `FULFILLED` und wird nur im Company-Bereich geändert.

### Bestellung im Webshop

Öffentliche Aufrufe laufen über `/api/shop/{kennung}/...` ohne Anmeldung und mit Rate-Limit. Der Partner wird nur aus
der Shop-Kennung bestimmt; Preise, Steuersätze und Freischaltung liest der Server selbst, Preisangaben des Browsers
werden ignoriert. Gast- und Kontobestellungen verwenden denselben Bestellkern wie das Portal.

Die Firma schaltet Webshops je Partner frei. Sie legt für 15 Punkte fest, was Partner ändern dürfen (Vorgaben „Basic“
und „Advanced“) und ob eine Änderung freigegeben werden muss. Eine Einreichung ist ein unveränderlicher Stand; bis zur
Freigabe bleibt der bisherige Stand online.

### Provision und Karrierestufen

Die Provision je Position ist PP × Menge × Satz und wird kaufmännisch auf Cent gerundet. Der Satz ergibt sich aus der
Karrierestufe des Partners und dem Provisionsmodell des Artikels. Gebucht wird als unveränderliche
`CommissionMovement`; Korrekturen sind eigene Buchungen mit Grund. QP aus abgeschlossenen Bestellungen führen
automatisch zur nächsten Stufe, eine Rückstufung ist nur durch die Firma mit Grund möglich. Alle Beträge sind
„vorläufig“, weil es noch keine Abrechnung gibt. Der Bonuspool ist ein Konto je Firma und für Partner nicht sichtbar.

### E-Mail-Versand

E-Mails werden in derselben Transaktion wie der auslösende Vorgang in eine Outbox geschrieben und danach von einem
Scheduler mit Wiederholungen über SMTP versendet. Ein Mailfehler verhindert daher keine Bestellung. Auf der
öffentlichen Demo-Umgebung werden alle E-Mails an ein Testpostfach umgeleitet. Die E-Mail beim Abschluss einer
Bestellung ist vorhanden, aber standardmäßig ausgeschaltet.

### Einschulung (Testbetrieb)

Zuteilung, Durchführung, Nachweis und E-Mails sind umgesetzt, laufen aber nur im Entwicklungs- und Testmodus. In der
gepackten Anwendung antworten die Einschulungsrouten mit 404. Ein Einschulungsbonus wird noch nicht gebucht.

## 5. Datenmodell und technische Entscheidungen

- `Partner` gehört über `company_id` zu genau einer Firma und hat eine Karrierestufe und einen Aktivstatus. Die alte
  Spalte `commissionPercent` bleibt nur für Altdaten bestehen. Ein aktueller `PartnerTradeProof` ist optional 1:1
  zugeordnet. Logins sind über `PartnerLogin` an die unveränderliche OIDC-Kennung gebunden, nicht an die Partnernummer.
- `CompanyProfile` enthält neben der Steueridentifikation eine syntaktisch geprüfte
  Registerkennung (`GISA` für Österreich, sonst `OTHER_TRADE_REGISTER`).
- `Kunde` gehört genau zu einem Partner. Kunden- und Bestellabfragen verwenden die Zuordnung
  des authentifizierten Partners, nicht eine frei übergebene Partner-ID.
- `Product` speichert Artikelstammdaten; `ProductEnablement` bildet die Partner-Artikel-
  Freischaltung ab. Kategorien werden über die Kategoriebeziehung referenziert.
- `Order` wird explizit auf die PostgreSQL-Tabelle `orders` gemappt. `OrderItem` speichert die
  bestellte Menge und den Preis-Snapshot, damit spätere Artikelpreisänderungen alte Bestellungen
  nicht verändern.
- `CareerLevel`, `CommissionModel` und `CareerLevelRate` bilden Stufen, Modelle und Sätze je Firma ab.
  `CommissionMovement` speichert Stufe, Modell und Satz als Snapshot. Ältere Bestellungen behalten ihren
  `CommissionRecord` mit dem damaligen Prozentsatz.
- `PartnerShop` und `ShopSnapshot` trennen Entwurf, Einreichung und veröffentlichten Stand eines Webshops.
- Geldbeträge und Prozentsätze verwenden im Backend `BigDecimal`/PostgreSQL `numeric`. Die
  Frontend-Summen arbeiten mit Ganzzahl-Cents.
- Das Schema folgt Hibernate ORM; Flyway wird nicht verwendet. Bestehende Daten passen eigene Migrationsdienste beim
  Start an.

Weitere Feld- und Beziehungsdetails stehen in [DATA_MODEL.md](DATA_MODEL.md).

## 6. Rollen und Sicherheit

| Rolle | Erlaubter Bereich |
|---|---|
| `company` | nur die eigene Firma: Artikel/Kategorien, Partner, Endkunden, Freischaltungen, Webshop-Freigaben, Karrierestufen und Provisionen, Import/Export, alle Bestellungen und Statusänderungen |
| `partner` | eigenes Profil, eigene Endkunden, freigeschaltete Artikel, eigene Bestellungen, eigene Provision, eigener Webshop und eigenes Dashboard |
| Endkunde | kein Portalzugang; im Webshop Gastbestellung oder optionales Konto im getrennten Realm `papo-shop` |

Jede geschützte Resource verwendet `@RolesAllowed("company")` oder
`@RolesAllowed("partner")`. Partner-Services lösen den aktuellen Partner aus dem OIDC-Kontext
auf. Direkte URLs und manipulierte IDs ersetzen diese Prüfung nicht. Inaktive Partner werden
serverseitig vor neuen Schreibvorgängen blockiert. Untrusted HTML wird vor der Einfügung im
Frontend mit `escapeHtml` behandelt; Validierungs- und Fehlermeldungen bleiben deutsch und
enthalten keine Stacktraces oder Secrets.

Datensätze einer anderen Firma oder eines anderen Partners beantwortet das Backend wie nicht vorhandene. Derzeit
verwenden die Mitarbeiter einer Partnerfirma einen gemeinsamen Zugang; persönliche Zugänge liegen in PR #122 bereit.
Rollen wie Admin oder Mitarbeiter und ein vollständiges Änderungsprotokoll gibt es noch nicht.

## 7. Import und Datenherkunft

Das führende Stammdatensystem bleibt BMD. PAPO erhält im aktuellen Stand Artikel- und
Partnerdaten über Excel/CSV-Importe mit Vorschau, Spaltenmapping, Validierung, Duplikatprüfung
und Ergebnisbericht. Importdateien bleiben auf 2 MiB begrenzt und werden vor vollständigem
Einlesen geprüft. Artikel werden beim Import über die Artikelnummer erkannt. Musterdateien lassen sich herunterladen,
Partner, Artikel und Endkunden als Excel-Datei exportieren, Bestellungen und Provisionen als CSV. Das endgültige Format
der BMD-Nummern ist eine Annahme, bis anonymisierte Beispieldaten vorliegen. Eine direkte BMD-API ist nicht umgesetzt.

## 8. Tests und Nachweise

Die Backend-Tests liegen unter `backend/src/test/java/` und verwenden JUnit 5, Quarkus Test und
REST Assured, wo ein HTTP-Verhalten geprüft wird. Die fachlichen Testklassen sind nach den
Modulen getrennt, etwa `PartnerResourceTest`, `ProductResourceTest`, `EnablementResourceTest`,
`KundeResourceTest`, `OrderResourceTest`, `DashboardResourceTest`, die Importtests und die
Kategorietests.

Am 26.12.2026 liefen alle 658 Backend-Tests in 112 Klassen ohne Fehler, aufgeteilt auf drei parallele Läufe mit JDK 21.
Der Stand enthält den noch offenen PR #122. Die Oberfläche wurde dabei nicht geprüft; Browserprüfungen sind im
jeweiligen OpenSpec-Change belegt.

## 9. Betrieb und offene Betriebsgrenzen

CI/CD baut das Backend-Image unveränderlich pro Commit-SHA und stellt das statische Frontend
versioniert bereit. PostgreSQL, Keycloak und Caddy werden bei einer normalen Anwendungsversion
nicht neu erzeugt. Jeder Merge nach `main` startet Tests, Image-Bau und Deployment. Der Gateway auf der VM nimmt eine neue Version erst an,
wenn sie über HTTPS zweimal erfolgreich antwortet; sonst stellt er die vorige Version wieder her und der Deploy-Job
schlägt fehl. Die Datenbank wird dabei nie automatisch zurückgesetzt.

Die öffentliche Umgebung enthält nur Demo-Daten. Eine getrennte Staging-Umgebung und eine Sicherungskopie außerhalb der
VM fehlen noch. Eine zusätzliche SSH-Negativprüfung hat Chris am 28.09.2026 aus dem Abnahmeumfang genommen. Einzelheiten
stehen in [DEPLOYMENT.md](DEPLOYMENT.md).

## 10. Stand des Backlogs und Grenzen

| Backlog | Stand am 26.12.2026 |
|---|---|
| B-01 | Endkundenshop umgesetzt: Katalog, Gastbestellung, Kundenkonto, Statistik, Freigabe durch die Firma |
| B-02 | Shop-Gestaltung umgesetzt: Baukasten, Vorlagen, Design-Assistent, Rechte je Punkt |
| B-03 | Durch Karrierestufen mit automatischem Aufstieg nach QP ersetzt |
| B-04 | E-Mail-Versand umgesetzt; auf der Demo-Umgebung an ein Testpostfach umgeleitet |
| B-05 | Shop-Anfragen mit Posteingang umgesetzt; keine E-Mail-Benachrichtigung |
| B-06 | Direkte BMD-Schnittstelle nicht umgesetzt; Excel/CSV bleibt, Entscheidung offen |
| B-07 | Abrechnung und Auszahlung nicht umgesetzt; alle Provisionen bleiben vorläufig, Entscheidung offen |
| B-08 | Vorperiodenvergleich in beiden Dashboards umgesetzt |
| B-09 | Provision im Team einer Partnerfirma nicht umgesetzt, Entscheidung offen |

Weitere Lücken gegenüber dem Pflichtenheft der Firma, etwa Gutscheine und Aktionen (A-16), stehen in der
[Abweichungsliste](../Documentation/Abweichungen_Pflichtenheft.md) und im
[Pflichtenheft-Abgleich](../Specification/PFLICHTENHEFT_ABGLEICH.md). Den Verlauf der Entscheidungen hält der
[Phase-2-Backlog](../Specification/phase2_backlog.md) fest.

## Quellen

- [Funktionale Spezifikation](../Specification/functional_specification_document_partnerportal_final.md)
- [Datenmodell](DATA_MODEL.md)
- [Konventionen](CONVENTIONS.md)
- [Deployment-Dokumentation](DEPLOYMENT.md)
- [Setup](SETUP.md)
- [Requirements-Traceability-Matrix](REQUIREMENTS_TRACEABILITY.md)
