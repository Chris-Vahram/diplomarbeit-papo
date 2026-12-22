# Datenmodell — Partnerportal

ER-Diagramm und Entitätsbeschreibungen des fertigen Schemas (Phase 1–5). Rationale
hinter einzelnen Entscheidungen (z. B. kein `CommissionLevel`, Unit-Price-Snapshot)
steht in `openspec/changes/build-partnerportal-mvp/design.md` — hier nur das
Modell selbst.

## ER-Diagramm

```mermaid
erDiagram
    PARTNER ||--o{ PRODUCT_ENABLEMENT : "schaltet frei"
    PRODUCT ||--o{ PRODUCT_ENABLEMENT : "wird freigeschaltet"
    PRODUCT_IMAGE o|--o{ PRODUCT : "wird referenziert"
    ARTICLE_CATEGORY o|--o{ PRODUCT : "klassifiziert"
    PARTNER ||--o{ KUNDE : "legt an (ownerPartner)"
    PARTNER ||--o{ ORDER : "erstellt"
    KUNDE ||--o{ ORDER : "ist Kunde von"
    ORDER ||--|{ ORDER_ITEM : "enthält"
    PRODUCT ||--o{ ORDER_ITEM : "wird bestellt"
    ORDER ||--|| COMMISSION_RECORD : "erzeugt"
    ORDER ||--o{ ORDER_EMAIL : "löst aus"
    KUNDE ||--o{ CUSTOMER_DOI_TOKEN : "erhält Bestätigungslinks"
    KUNDE ||--o{ CUSTOMER_EMAIL : "löst DOI-Mails aus"
    PARTNER ||--o{ COMMISSION_RECORD : "erhält"
    PARTNER ||--o| PARTNER_TRADE_PROOF : "reicht ein"
    PARTNER ||--o{ PARTNER_LOGIN : "hat Logins"
    PARTNER ||--o| PARTNER_SHOP : "betreibt"

    COMPANY_PROFILE {
        Long id PK
        String businessName
        String taxCountry "ISO-3166-1 Alpha-2"
        BusinessTaxIdentifierType taxIdentifierType "VAT_ID oder NATIONAL_TAX_ID"
        String taxIdentifierValue "normalisiert, max. 64 Zeichen"
        String registerCountry "ISO-3166-1 Alpha-2"
        TradeRegisterIdentifierType registerType "GISA oder OTHER_TRADE_REGISTER"
        String registerValue "max. 64 Zeichen"
    }

    PARTNER {
        Long id PK
        String partnerNumber UK "kanonisch Großschreibung, z.B. PARTNER-DEMO; = Keycloak-Login"
        String name "Firmenname, optional"
        String salutation "HERR/FRAU/DIVERS, optional"
        String titlePrefix
        String firstName
        String lastName
        String titleSuffix
        String address "Straße und Hausnummer, PLZ, Ort, Land"
        String email
        String phone
        String taxCountry "ISO-3166-1 Alpha-2"
        BusinessTaxIdentifierType taxIdentifierType "VAT_ID oder NATIONAL_TAX_ID"
        String taxIdentifierValue "normalisiert, max. 64 Zeichen"
        String internalNote "nullable, max. 4.000 Zeichen, nur Company-DTO"
        BigDecimal commissionPercent "5.2, Preset 5/10/15 + individuell"
        boolean active "DB-Flag, nicht mit Keycloak synced"
    }

    PARTNER_TRADE_PROOF {
        Long id PK
        Long partner_id FK UK
        String registerCountry "ISO-3166-1 Alpha-2"
        TradeRegisterIdentifierType registerType
        String registerValue "max. 64 Zeichen"
        String version "Versionskennung"
        bytea data "validierte PDF/JPEG/PNG-Daten"
        String contentType
        String filename "nur Anzeige"
        long sizeBytes "max. 10 MiB"
        Instant uploadedAt
        PartnerTradeProofStatus status "PENDING, ACCEPTED, REJECTED"
        Instant reviewedAt
        String rejectionReason "nullable"
        String companyUploadVersion "nullable; current version if uploaded by company"
    }

    PARTNER_SHOP {
        Long id PK
        Long partner_id FK UK
        String kennung UK "3-40 Zeichen a-z, 0-9, einzelne Bindestriche"
        Instant releasedAt "nullable = nie freigegeben"
        boolean offlineByCompany
        String offlineReason "nullable, max. 500 Zeichen"
        Instant createdAt
    }

    PRODUCT {
        Long id PK
        String name
        String articleNumber "30, BMD-Artikelnummer, eindeutig je Firma"
        BigDecimal netPriceAt "12.4, Nettopreis AT (Stammwert)"
        BigDecimal price "10.2, Bruttopreis AT, aus netPriceAt abgeleitet"
        BigDecimal taxRatePercent "5.2, 20/13/10/0, Standard 20"
        BigDecimal netPriceDe "12.4, optional"
        BigDecimal taxRateDe "5.2, 19/7/0, optional"
        BigDecimal pp "10.2, Provisionspunkte"
        BigDecimal qp "10.2, Qualifikationspunkte"
        String productGroup "A-E"
        String description
        boolean available
        Long article_category_id FK "optional"
        String imageUrl
        Long image_id FK "optional; gespeichertes Galeriebild"
    }

    PRODUCT_IMAGE {
        Long id PK
        bytea data "validierte PNG/JPEG/WEBP-Daten"
        String contentType
        String filename "nur Anzeige, nicht als Speicherpfad"
        long sizeBytes
        Instant uploadedAt
    }

    ARTICLE_CATEGORY {
        Long id PK
        String name UK "1–255 Zeichen, normalisiert eindeutig"
        String normalized_name UK
        boolean active "deaktivierte Bestandszuordnung bleibt erlaubt"
    }

    PRODUCT_ENABLEMENT {
        Long id PK
        Long partner_id FK
        Long product_id FK "UNIQUE(partner_id, product_id)"
    }

    KUNDE {
        Long id PK
        CustomerType customerType "PRIVAT oder FIRMA"
        String companyName "Pflicht bei FIRMA"
        Salutation salutation "Pflicht im Portal"
        String lastName "Pflichtfeld"
        String firstName "Pflicht im Portal"
        String address "Pflicht im Portal, Land AT/DE; nach DOI-Ablauf null"
        String deliveryAddress "optional, abweichende Lieferadresse"
        String email "Pflichtfeld im Portal"
        String phone "Pflicht im Portal"
        CustomerLanguage language "DE oder EN, nur gespeichert"
        Instant createdAt "null bei Bestandskunden"
        Long ownerPartner_id FK "Scoping: nur eigene Kunden sichtbar"
        DoiStatus doiStatus "OFFEN, BESTAETIGT, ABGELAUFEN; null bei Shop-Kunden"
        Instant doiDeadline "Ende des aktuellen Links"
        boolean doiLegacy "Bestand vor DOI"
    }

    CUSTOMER_DOI_TOKEN {
        Long id PK
        Long kunde_id FK
        String tokenHash "SHA-256, UNIQUE; Klartext nur in der Mail"
        Kind kind "INITIAL, REMINDER"
        Instant expiresAt
        Instant usedAt
    }

    CUSTOMER_AUTHORIZATION {
        Long id PK
        Long kundeId "kein FK, bleibt nach Löschung"
        Long partnerId
        String loginSubject
        UUID processId
        String authorizationTextVersion
        String privacyVersion "Hash oder PLATZHALTER"
    }

    CUSTOMER_DELETION_LOG {
        Long id PK
        Long kundeId "kein FK, keine Personendaten"
        Step step "PARTIAL, FINAL, MANUAL"
        Instant deletedAt
    }

    ORDER {
        Long id PK
        LocalDate orderDate
        Long partner_id FK "auto-zugewiesen bei Erstellung"
        Long kunde_id FK
        OrderStatus status "SUBMITTED, REVIEWED, FULFILLED"
        BigDecimal orderValue "10.2, brutto, aus OrderItems abgeleitet"
        BigDecimal netValue "10.2, netto, abgeleitet"
        BigDecimal taxValue "10.2, USt = brutto - netto"
        String priceZone "AT, DE; nach Lieferland, Shop immer AT"
        String customerType "Snapshot Endkunde beim Absenden"
        String customerCompanyName "Snapshot"
        String customerSalutation "Snapshot"
        String customerFirstName "Snapshot"
        String customerLastName "Snapshot"
        Address billing "billing_*, Snapshot Rechnungsadresse"
        Address shipping "shipping_*, Lieferadresse oder Kopie der Rechnungsadresse"
    }

    ORDER_ITEM {
        Long id PK
        Long order_id FK
        Long product_id FK
        int quantity
        BigDecimal unitPriceSnapshot "10.2, Bruttopreis zum Bestellzeitpunkt"
        BigDecimal taxRatePercentSnapshot "5.2, Steuersatz zum Bestellzeitpunkt"
        BigDecimal unitNetSnapshot "12.4, Nettopreis zum Bestellzeitpunkt, alt: leer"
    }

    ORDER_EMAIL {
        Long id PK
        Long order_id FK "UNIQUE mit type + recipientRole"
        String type "ORDER_CONFIRMATION, ORDER_NOTICE_PARTNER, ORDER_NOTICE_COMPANY, SHIPPING_CONFIRMATION"
        String recipientRole "CUSTOMER, PARTNER, COMPANY"
        String recipientAddress "voll nur solange offen, danach maskiert/leer"
        String status "PENDING, SENDING, SENT, FAILED, SKIPPED"
        int attempts
    }

    COMMISSION_RECORD {
        Long id PK
        Long order_id FK "UNIQUE (1:1 mit Order)"
        Long partner_id FK
        BigDecimal orderValue "10.2, Berechnungsbasis-Snapshot (netto)"
        BigDecimal commissionPercentUsed "5.2, Prozentsatz-Snapshot"
        BigDecimal commissionValue "10.2, berechneter Betrag"
    }
```

`Order` mappt in der DB auf Tabelle `orders` (`ORDER` ist ein reserviertes
SQL-Wort in PostgreSQL) — siehe `docs/CONVENTIONS.md`.

## Entitäten im Detail

### Partner
Ein Vertriebspartner (Firma). `commissionPercent` ist ein einfaches numerisches
Feld (kein `CommissionLevel`), von der Firma per Dropdown (5/10/15 % oder
individueller Wert) gesetzt. `active` ist ein reines DB-Flag — Keycloak weiß
nichts von Aktiv/Inaktiv; `CurrentPartner.resolve()` prüft es serverseitig bei
jedem partnerbezogenen Request. Der Login-Link läuft über `PartnerLogin`
(siehe unten): `resolve()` sucht die Bindung zum verifizierten OIDC-Subject
(`sub`, Keycloak-Benutzer-ID). `partnerNumber` wird bei jedem Schreibzugriff
(Anlage/Bearbeitung/Import) auf Großschreibung kanonisiert, damit der
case-sensitive Unique-Constraint je Firma (`company_id`, `partnerNumber`)
Groß-/Kleinschreibungs-Duplikate verhindert.
Ohne aktive Bindung ist kein Partner-Login möglich (Release B, kein Benutzername-Fallback mehr).
Seit `extend-partner-master-data` (09.12.2026) hat ein Partner Anrede (`HERR`/`FRAU`/`DIVERS`, optional),
Titel vorne, Vorname, Nachname (beide Pflicht), Titel hinten und einen optionalen Firmennamen
(`companyName` auf der bisherigen Spalte `name`). Angezeigt wird `displayName()`: Firmenname, sonst
„Titel Vorname Nachname, Titel“. `PartnerMasterDataMigrationService` übernimmt beim Start den alten
Namen als Nachnamen und führt bei Partnern, Endkunden und Shop-Kundenkonten Straße und Hausnummer
zu einem Feld `street` („Straße und Hausnummer“) zusammen; die alte Spalte `housenumber` bleibt leer.
`internalNote` ist eine optionale Plain-Text-Notiz mit maximal 4.000 Zeichen,
die ausschließlich in Company-Partnerantworten enthalten ist. Partner-
Self-Service, Importe, Exporte, Bestellungen und Provisionsantworten erhalten
dieses Feld nicht. Die Firma verwaltet außerdem genau eine syntaktisch geprüfte
Steueridentifikation aus Land, Art (`VAT_ID` oder `NATIONAL_TAX_ID`) und Wert;
Details und Grenzen stehen in [`docs/TAX_IDENTIFIERS.md`](TAX_IDENTIFIERS.md).
Zusätzlich kann ein Partner genau einen aktuellen Trade-Proof mit geprüfter
Registerkennung und PDF/JPEG/PNG-Datei besitzen. Ein Ersatz überschreibt den
aktuellen Datensatz ohne Historie; der Status wird durch die Firma geprüft und
ändert `active` nicht automatisch. Binärdaten werden nicht in normalen
Partner-DTOs ausgeliefert.

### PartnerLogin (Tabelle `partner_login`)
Bindet ein verifiziertes OIDC-Subject (`oidcSubject`, eindeutig) an einen Partner;
mehrere Logins pro Partner sind möglich (heute geteilter Login, später persönliche
Konten). `createdBy`/`revokedBy` speichern das Subject des handelnden Firmenbenutzers.
Entfernen ist weich (`revokedAt`): ein entfernter Login löst nie mehr auf, und ein
Partner mit irgendeiner (auch entfernten) Bindung bekommt keinen Benutzername-Fallback.
Verwaltet nur von der Firma (`/api/company/partners/{id}/logins`, Dialog „Logins“).

### CompanyProfile (Tabelle `companyprofile`)
Die Firma ist der Mandant (`add-company-tenancy`). `Partner`, `Product`,
`ArticleCategory` und `ProductImage` tragen `company_id`; alle übrigen Daten hängen über
Partner, Bestellung oder Shop an genau einer Firma. Firmenbenutzer lesen und ändern nur
ihr eigenes Profil (Firmenname, Steueridentifikation, Registerkennung, „E-Mail für
Bestellhinweise“ `orderNoticeEmail`) über `/api/company/profile`. Migrierte Datenbanken behalten
die Altspalte `singletonkey` (nullable, Firma 1 = `CURRENT`) nur für ein zurückgerolltes Release-A-Image.
Partnernummer und Kategoriename sind je Firma eindeutig. Demo-Werte sind synthetisch.

### CompanyLogin (Tabelle `company_login`)
Bindet ein verifiziertes OIDC-Subject (eindeutig) an genau eine Firma, gleiche Form wie
`PartnerLogin`. `CurrentCompany.resolve()` ermittelt daraus die Firma jedes
Firmen-Requests; Header, Host, Query und Body wählen nie die Firma. Ein Subject ist
entweder als Firma oder als Partner gebunden, nie beides (gemeinsame Sperre
`login_subject:<sub>`). Angelegt nur über `deploy/tenancy/provision-company.sql`.

### PartnerTradeProof
`PartnerTradeProof` ist eine optionale 1:1-Beziehung zu `Partner` für genau das
aktuelle Nachweisdokument. Partner dürfen ihren eigenen Nachweis hochladen oder
ersetzen und den eigenen Status sehen. Die Firma darf Metadaten und das private
Dokument abrufen sowie die aktuelle Version akzeptieren oder ablehnen. Uploads
sind auf 10 MiB und verifizierte PDF/JPEG/PNG-Inhalte begrenzt; Downloads setzen
`Cache-Control: private, no-store` und `X-Content-Type-Options: nosniff`.
Auch die Firma kann den aktuellen Nachweis ersetzen. Bei einem Firmen-Upload
entspricht `companyUploadVersion` der aktuellen Version. Beim nächsten
Partner-Upload wird das Feld wieder geleert. Es gibt keine Dateihistorie.

### PartnerTraining (Tabelle `partner_training`)
Einzelne Grund- und Wiederholungsschulungen eines Partners sind der Firma,
dem Partner und einem Fachbereich zugeordnet. `trainedOn` ist das fachliche
Datum, `createdAt` und `createdBy` erfassen die Eintragung. Der Schulungsstand
wird aus den Ereignissen berechnet und nicht gespeichert.

### PartnerShop
Optionale 1:1-Beziehung zu `Partner` (Tabelle `partner_shop`) für den öffentlichen
Endkundenshop (B-01, `add-partner-shop-foundation`). Der Datensatz entsteht beim
ersten Aufruf durch Firma oder Partner. `kennung` ist plattformweit eindeutig,
wird aus dem Partnernamen vorgeschlagen (Umlaute transliteriert, bei Kollision
Zahlensuffix), nie aus der Partnernummer, und nur von der Firma geändert; der
Shop ist unter `/shop/<kennung>` erreichbar. Der wirksame Status wird nicht
gespeichert, sondern berechnet: `NOT_RELEASED` (kein `releasedAt`),
`OFFLINE_COMPANY` (`offlineByCompany`, Grund für den Partner sichtbar),
`OFFLINE_INACTIVE` (`Partner.active == false`), `OFFLINE_NO_ARTICLES` (keine
freigeschaltete, verfügbare Artikel), sonst `ONLINE`. Erneute Freigabe löscht
den Grund. Öffentlich ausgeliefert werden nur Kennung und Anzeigename.

### Product
Zentral von der Firma verwaltete Artikel. `available` steuert Bestellbarkeit
unabhängig von der partnerspezifischen Freischaltung (`ProductEnablement`) —
ein Produkt kann für einen Partner freigeschaltet, aber gerade nicht
verfügbar sein (z. B. ausverkauft); beides muss zutreffen, damit ein Partner
es bestellen kann. `articleCategory` ist eine optionale Zuordnung zu einer von
der Firma verwalteten Artikelkategorie und die **einzige** Quelle des Kategorienamens
(derive-product-category-from-catalog, 16.10.2026). Anfragen und Importe dürfen einen
Kategorienamen nennen; er wird über den Katalog aufgelöst. Die alte Textspalte `category`
ist nicht mehr gemappt (bestehende Datenbanken behalten sie ungenutzt, auf der VM leer).
`price` ist der Bruttopreis inkl. USt, den die Firma eingibt; `taxRatePercent` ist der
USt-Satz des Artikels (erlaubt 20, 13, 10 oder 0 %, Standard 20 %; add-article-tax-rate,
vorläufige Entscheidung vom 15.10.2026). Netto = Brutto / (1 + Satz/100), kaufmännisch auf
zwei Stellen gerundet (`ArticleTax`). Beim Start setzt `ArticleTaxMigrationService` bei
Bestandsartikeln ohne Satz 20 % und lässt den Preis unverändert als Brutto stehen.

Seit `extend-article-master` (04.12.2026) ist `netPriceAt` (vier Nachkommastellen) der Stammwert;
`price` wird daraus abgeleitet (Brutto je Stück, kaufmännisch auf Cent). Vier Nachkommastellen
stellen jeden zweistelligen Bruttopreis exakt wieder her. Optional gibt es eine Preiszone DE
(`netPriceDe`, `taxRateDe` 19/7/0); seit `snapshot-order-addresses` nutzen Portalbestellungen mit
Lieferland DE diese Zone, alle anderen AT. `articleNumber` ist die sichtbare
BMD-Artikelnummer (Text, führende Nullen bleiben, eindeutig je Firma über `articleNumberNormalized`).
`pp`, `qp`, `productGroup` (A–E) und der optionale `specialistArea` (Fachbereich-Katalog der Firma,
Tabelle `specialist_areas`) ergänzen den Stamm. `ArticleMasterMigrationService` füllt beim Start
Netto, vorläufige Nummern `PAPO-<id>`, PP/QP 0 und Gruppe E und gleicht nach einem Rollback
geänderte Bruttopreise ab.
`imageUrl` bleibt für externe Bild-URLs erhalten; bei einem
hochgeladenen oder aus der Galerie gewählten Bild verweist `image` optional auf
einen gespeicherten `ProductImage`-Datensatz.

`qualifiesOwnership` und `requiresInstruction` sind zwei unabhängige optionale Ja/Nein-Werte.
`null` bedeutet „Offen“. Nur qualifizierender Besitz verlangt bei der Artikelpflege einen
Fachbereich. Neue Importartikel können beide Werte über optionale Excel/CSV-Spalten setzen. Fehlende, leere oder als Offen bezeichnete Werte bleiben offen. Die Artikelpflege allein löst keine Bestellaktion aus.

### PartnerOwnership

Die Firma erfasst Besitz mit Partner, Artikel, gespeichertem Fachbereich, Beginn, Belegreferenz
und Ersteller. Das optionale Ende enthält Datum und Bearbeiter. Die Firmensperre serialisiert
Erfassung, Beendigung und Artikeländerungen. Eine spätere Änderung des Fachbereichs,
Verlust der Artikelqualifikation oder Deaktivierung des Fachbereichs setzt bei aktiven
betroffenen Einträgen `reviewRequiredAt`. Dieser Zeitpunkt bleibt auch nach einer Rückänderung
erhalten. Für eine erneute Prüfung im Pilot endet der alte Eintrag und ein neuer wird erfasst.
Der Schulungsdialog berechnet die Berechtigung aus aktivem Partner, aktivem Fachbereich,
Grundschulung und mindestens einem aktiven, qualifizierenden, nicht prüfpflichtigen Besitz.

### CustomerInstruction und InstructionAssignment (lokaler Pilot)

Ein Einschulungsfall speichert Firma, Auftrags- und Positionsreferenz, Verkäufer,
Fachbereich, Zuteilung, Status und Revision. Die Kombination aus Firma und beiden Referenzen
ist eindeutig. Jede Zuteilung erzeugt einen Historieneintrag mit Partner, Bearbeiter und Zeitpunkt.
Eine synthetische Bestätigung speichert die ursprüngliche Zuteilungsrevision, Person, Belegreferenz
und Zeitpunkt in derselben Transaktion wie die Berechtigungsprüfung. Ein identischer Wiederholungsversuch
liefert dieselbe Übergabe. Der ausdrückliche Abschluss ohne berechtigte Person und die einmalige
separate Korrektur bewahren Original, Zeitpunkt, Bearbeiter und Grund.

**Lokaler Bestellanschluss A, 22.12.2026:** Drei Testquellen sind durch die vorhandenen
Referenzspalten getrennt (synthetisch `+Auftrag/+Position`, gespeicherter Test
`-Auftrag/+Position`, Bestelltest `+Auftrag/-Position`). API-interne Übergaben liefern für die
letzten beiden Quellen `stored-test:` bzw. `order-test:` und positive Referenzen. A nutzt
gespeicherte Bestellmomentaufnahmen und eine ausdrücklich bestätigte Liste von Firma/Artikel-ID;
die Fallanlage erfolgt im selben Transaktionskontext wie die Bestellung. Berechtigter Verkäufer
zuerst, sonst berechtigter Ersatz mit geringster offener Bestelltestlast, bei Gleichstand kleinste ID.
Keine neue Schemaänderung. Der Auslöser ist standardmäßig aus und auf DEV/TEST begrenzt.

**Firmenverwaltung B, 22.12.2026:** `instruction_assignment.reason` (nullable, höchstens 500 Zeichen)
speichert den optionalen Grund einer manuellen Zuteilung. Die Firmen-API `/api/company/instructions`
liest und ändert nur Bestelltestfälle der eigenen Firma, ausschließlich in DEV/TEST. Name und
Lieferadresse des Endkunden kommen aus der Momentaufnahme der Bestellung.

**Durchführung und Nachweis C, 22.12.2026:** `instruction_assignment` speichert zusätzlich Annahme (Zeitpunkt und
Login) und optionalen Termin; der Status bleibt `ZUGETEILT`. Eine Neuzuteilung erzeugt einen Eintrag ohne Annahme.
`InstructionProof` (Tabelle `instruction_proof`, höchstens einer je Fall) enthält Art (Online- oder Papierformular),
Name der ausführenden Person, Datum, Bemerkung, Login und beim Papierformular die Datei. Er entsteht zusammen mit der
Bestätigung und bleibt unverändert. Der Name ist eine Angabe des Partners und kein Identitätsnachweis (P4).

**Mails D, 22.12.2026:** `InstructionEmail` (Tabelle `instruction_email`) ist eine weitere Outbox neben Bestell- und
Endkundenmails, höchstens eine Zeile je Fall, Art (Bestätigung, Korrektur) und Empfänger (Endkunde, Firma).
`possibleDeliveries` zählt Versuche, die angekommen sein könnten; davon hängt ab, ob eine
Korrekturmail nötig ist. `customer_instruction.correction_reason_shared` hält fest, ob der Endkunde den
Korrekturgrund erfährt. `CompanyProfile.contactEmail` und `contactPhone` sind optionale Kontaktangaben für diese Mails.

**Persönliche Partner-Logins, 22.12.2026:** `partner_login.person_name` ist der von der Firma eingetragene Name der Person,
leer bedeutet gemeinsamer Login. `instruction_proof.personal_login` und `confirmed_by_subject` halten fest, ob und mit welchem
persönlichen Login bestätigt wurde; ältere Zeilen sind leer und gelten als nicht nachgewiesen. Das Subject verlässt den
Einschulungsteil nicht. Der Nachweis gilt für das Konto, nicht für die Anwesenheit der Person.

Die spätere dauerhafte produktive Herkunftskennung, ein geprüfter
Identitätsnachweis und Provisionsbuchung sind noch offen. Siehe A–D im
[Aufgabenplan](../Specification/AUFGABENPLAN_2026-12.md#4c2--reihenfolge-a-bis-d).

### ArticleCategory
Eine von der Firma verwaltete Artikelkategorie. `name` wird nach Trim und
Unicode-validierter Längenprüfung gespeichert; `normalized_name` ist
case-insensitive eindeutig. `active=false` verhindert neue Artikelzuordnungen
und Importzeilen, lässt bestehende Artikelzuordnungen aber unverändert. Es
gibt keinen DELETE-Endpunkt. Der Seeder verknüpft Kategorien direkt; die frühere
Start-Migration wurde nach dem VM-Check vom 16.10.2026 entfernt.

### ProductImage
Ein serverseitig gespeichertes Artikelbild. Die binären Daten liegen direkt in
PostgreSQL als `bytea`; `contentType` wird aus dem Dateiinhalt validiert und
nicht aus dem Dateinamen übernommen. Der ursprüngliche UTF-8-Dateiname dient
nur zur Anzeige. Ein Bild kann von mehreren Artikeln aus der Galerie
wiederverwendet werden.

### ProductEnablement
Reine Zuordnungstabelle Partner × Product. Die Existenz einer Zeile bedeutet
„freigeschaltet"; Deaktivieren löscht die Zeile ersatzlos (kein Soft-Delete).

### Kunde
Der Endkunde, für den ein Partner bestellt. Wiederverwendbar über mehrere
Bestellungen hinweg. Pflicht im Portal (`add-customer-master-data`): Kundentyp Privat/Firma,
bei Firma der Firmenname, Anrede, Vor- und Nachname (bei Firma die Kontaktperson), E-Mail,
Telefon, Rechnungsadresse mit Land `AT`/`DE` und Sprache; die Lieferadresse ist optional. Der
Anzeigename ist bei Firmen der Firmenname, sonst Vor- und Nachname. Shop-Kunden sind immer
„Privat“; seit `snapshot-order-addresses` wählen auch sie das Land `AT`/`DE`. `ownerPartner` scoped den Datensatz auf den anlegenden Partner — ein Partner
sieht nie die Kunden eines anderen Partners; die Firma sieht Kundendaten nur
indirekt über die Bestelldetails.

Portal-Kunden durchlaufen ein Double-Opt-In (`add-customer-double-opt-in`): Anlage nur mit
vier bestätigten Checkboxen (Ermächtigung, Datenschutz, Widerruf, AGB), danach `OFFEN` mit
14 Tagen Frist. Bestellbar ist nur `BESTAETIGT`. Nach Fristablauf `ABGELAUFEN` (Anrede,
Telefon, beide Adressen und Sprache gelöscht; Kundentyp, Firmenname, Name und E-Mail
bleiben), ein Reminder mit 7-Tage-Link, danach endgültige Löschung. Eine geänderte
E-Mail startet das DOI neu. Shop-Kunden haben keinen DOI-Status.

### CustomerDoiToken, CustomerAuthorization, CustomerDeletionLog, CustomerEmail
Bestätigungslinks (nur Hash gespeichert, einmal verwendbar, neuer Link entwertet alte),
Ermächtigungsprotokoll je Anlage (Partner, Login, Vorgangs-ID, Textversionen; keine
Kundendaten), Löschprotokoll (nur IDs und Zeitpunkte; `MANUAL` = vom Partner gelöscht, nur Endkunden
ohne Bestellungen) und die Outbox der DOI-Mails
(gleiche Sendelogik wie `OrderEmail`; der Link-Token wird nach dem Versand geleert).

### Order (Tabelle `orders`)
Eine Bestellung, automatisch dem erstellenden Partner zugewiesen (nie ein vom
Client mitgeschickter Wert). `orderValue` wird bei Erstellung aus den
`OrderItem`s berechnet und danach nicht mehr neu berechnet — ändert sich
später der Produktpreis oder Steuersatz, bleibt der historische Bestellwert unverändert.
`orderValue` ist brutto; `netValue` wird aus den ungerundeten Zeilen-Nettowerten summiert
und einmal gerundet, `taxValue` ist die Differenz (Netto + USt = Brutto). Bestandsbestellungen
erhalten Netto/USt beim Start mit 20 % (nur Anzeige, Provisionen bleiben unverändert).
Status-Workflow `SUBMITTED → REVIEWED → FULFILLED`, nur von der Firma
änderbar.

Seit `snapshot-order-addresses` (15.12.2026) speichert die Bestellung beim Absenden den Endkunden:
Kundentyp, Firmenname, Anrede, Vor- und Nachname, Rechnungsadresse (`billing_*`) und Lieferadresse
(`shipping_*`, ohne eigene Lieferadresse eine Kopie der Rechnungsadresse), dazu `priceZone`
(`DE` bei Lieferland DE, sonst `AT`; Shop immer `AT`). Ansichten, Beleg, Mails und CSV-Export lesen diese
Werte; `kunde_id` bleibt für Zuordnung, Dashboard und Provision. `OrderCustomerSnapshotMigrationService`
füllt Bestandsbestellungen (`price_zone` leer) einmalig aus den aktuellen Kundendaten mit Zone AT
(Grenze siehe A-10 in `Documentation/Abweichungen_Pflichtenheft.md`).

### OrderItem
Eine Bestellzeile (Artikel + Menge). `unitPriceSnapshot` speichert den
Bruttopreis, `taxRatePercentSnapshot` den Steuersatz, seit `extend-article-master` auch
`unitNetSnapshot`, `ppSnapshot`, `qpSnapshot` und `productGroupSnapshot` (Werte der Preiszone der
Bestellung, DE-Brutto aus DE-Netto abgeleitet; bei älteren
Zeilen leer, deren Summen bleiben unverändert) zum Bestellzeitpunkt — schützt historische Bestellungen und
Provisionen vor späteren zentralen Preisänderungen.

### CommissionRecord
Wird einmalig bei Bestellerstellung erzeugt (1:1 mit `Order`). Sowohl die
Berechnungsbasis (`orderValue`) als auch der verwendete Prozentsatz
(`commissionPercentUsed`) werden auf dem Record selbst gespeichert
(Snapshot) — eine spätere Änderung von `Partner.commissionPercent` verändert
keine bereits existierenden Provisionsdatensätze rückwirkend. Basis ist seit
add-article-tax-rate der Nettowert der Bestellung (`Order.netValue`); vorher angelegte
Records behalten ihre Bruttobasis und werden nicht neu berechnet.

### OrderEmail (Tabelle `order_email`)
Outbox für Bestell-E-Mails (B-04, `send-order-emails`): wird in derselben Transaktion wie
die Bestellung bzw. der Wechsel auf `FULFILLED` angelegt und von einem Scheduler einzeln
versendet (mit Wiederholungen). Pro Bestellung, Typ und Empfängerrolle höchstens ein
Eintrag. Die volle Adresse steht nur, solange die Mail offen oder fehlgeschlagen ist; nach
dem Versand bleibt nur die maskierte Adresse (`a***@example.at`), übersprungene Einträge
speichern keine Adresse. Fehlgeschlagene Einträge verlieren die Adresse 90 Tage nach dem Anlegen (Entscheidung 15.10.2026, kein gesetzlicher Wert).

## Geld-Konvention
Alle Geldbeträge (`price`, `unitPriceSnapshot`, `orderValue`, `netValue`, `taxValue`,
`taxRatePercent`,
`commissionPercent`, `commissionPercentUsed`, `commissionValue`) sind
`java.math.BigDecimal` / SQL `numeric` — nie `double`/`float` (siehe
`docs/CONVENTIONS.md`).
