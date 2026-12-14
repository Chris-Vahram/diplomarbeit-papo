# order-emails Specification

## Purpose
E-mails around a portal or shop order. This file currently holds only the legal-text links in the customer confirmation and the confirmation note in the partner notice; the base requirements follow with the archive of `send-order-emails`.

## Requirements
### Requirement: Legal texts in the order confirmation
The order confirmation to the end customer (portal and shop orders) SHALL contain a section „Rechtstexte zu Ihrer Bestellung“ with links to the public pages of the AGB and Widerrufsbelehrung in the versions stored on the order, not the company's current versions. If a stored version is `PLATZHALTER`, the mail SHALL additionally show „Platzhalter – kein gültiger Rechtstext. Testbetrieb: Es wird keine echte Bestellung ausgelöst.“

#### Scenario: Confirmation links the confirmed versions
- **WHEN** the company changes its AGB after an order was placed but before the confirmation is sent
- **THEN** the sent confirmation links the AGB version stored on the order

#### Scenario: Placeholder texts
- **WHEN** an order confirmation is rendered for an order with AGB version `PLATZHALTER`
- **THEN** the mail contains the placeholder notice

### Requirement: Confirmation note in the partner notice
The order notice to the partner SHALL state when the confirmation was recorded: for partner orders „Sie haben am <Datum> um <Uhrzeit> bestätigt, dass Sie im Auftrag des Endkunden bestellen und dieser über Widerrufsbelehrung und AGB informiert wurde.“, for company manual orders „Die Bestellung wurde von <Firma> in Ihrem Namen erfasst und am <Datum> um <Uhrzeit> bestätigt.“ The text SHALL NOT reference specification sections.

#### Scenario: Partner order notice
- **WHEN** the partner notice for a confirmed partner order is rendered
- **THEN** it contains the confirmation sentence with date and time in Austrian format

### Requirement: Order mails as HTML with text alternative
Every order mail (order confirmation, shipping confirmation, partner notice, company notice) SHALL be sent as an HTML e-mail in the same layout as the DOI e-mails, with a plain-text alternative carrying the same content. The HTML SHALL show the articles as a table (prices only in partner and company notices) and the legal-text links as named links; all user-supplied text SHALL be escaped.

#### Scenario: Customer confirmation as HTML
- **WHEN** the order confirmation for an end customer is sent
- **THEN** it has an HTML part and a text part, both list the ordered articles, and neither shows prices
