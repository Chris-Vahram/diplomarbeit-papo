# legal-text-versions Specification

## Purpose
Immutable storage of every AGB, Widerrufsbelehrung and Datenschutzerklärung version and a public, printable page per version, so an end customer can always retrieve the version that applied to an order or consent.

## Requirements
### Requirement: Immutable legal text versions
The system SHALL store every version of a company's AGB, Widerrufsbelehrung and Datenschutzerklärung under its version identifier (shortened SHA-256 of the text, as used for consent records) together with the time it was first stored. A stored version SHALL never be changed or deleted. Versions SHALL be stored when the company saves a changed legal text, when a consent (order confirmation or end-customer creation) records a version, and once at startup for the current texts of all companies. Storing an already existing version SHALL have no effect.

#### Scenario: Company changes the AGB
- **WHEN** the company saves a new AGB text
- **THEN** a new version is stored and the previous version remains retrievable unchanged

#### Scenario: Existing texts after deployment
- **WHEN** the application starts for the first time after this change
- **THEN** the current AGB, Widerrufsbelehrung and Datenschutzerklärung of every company are stored as versions

### Requirement: Public legal text page per version
The system SHALL provide a public page without login at `/rechtstexte/<art>/<version>` (art `agb`, `widerruf` or `datenschutz`) that shows exactly the requested version with its kind and „Fassung vom <Datum>“, and offers „Drucken / Als PDF speichern“ and „Herunterladen“ (text file). Unknown combinations SHALL show a neutral not-found message. The version `PLATZHALTER` SHALL show the placeholder notice „Platzhalter – kein gültiger Rechtstext. Testbetrieb: Es wird keine echte Bestellung ausgelöst.“ The backing API SHALL be rate-limited, read-only and independent of the shop kill switch; the page SHALL not be indexed and SHALL send no referrer.

#### Scenario: Customer opens the AGB link from the mail
- **WHEN** an end customer opens the AGB link of an order confirmation after the company changed its AGB
- **THEN** the page shows the AGB version confirmed for that order, not the current one

#### Scenario: Save the text
- **WHEN** the visitor chooses „Herunterladen“
- **THEN** the browser saves the displayed text as a file named after kind and version

#### Scenario: Unknown version
- **WHEN** a visitor requests a version that does not exist
- **THEN** the page shows „Diese Fassung wurde nicht gefunden.“ and the API answers 404
