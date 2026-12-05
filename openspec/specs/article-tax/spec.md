# article-tax Specification

## Purpose
Article prices and USt: net master price per price zone, derived gross price, allowed tax rates and the totals rule for orders, carts and receipts.

## Requirements

### Requirement: Gross price and tax rate per article
Each article SHALL store its unit price as a net amount (excluding USt, up to four decimal places) with a tax rate for price zone AT. Allowed AT tax rates SHALL be 20, 13, 10 and 0 percent; the default SHALL be 20 percent. The AT gross unit price SHALL be derived from the net price and kept with the article for all places that show or charge gross prices.

#### Scenario: New article gets default tax rate
- **WHEN** the company creates an article with an AT net price and no tax rate
- **THEN** the system stores the article with AT tax rate 20

#### Scenario: Invalid tax rate rejected
- **WHEN** the company saves an article with an AT tax rate outside 20, 13, 10, 0 or a DE tax rate outside 19, 7, 0
- **THEN** the system rejects the save with the German message "Bitte einen gültigen Steuersatz wählen."

#### Scenario: Gross derived from net
- **WHEN** the company saves an article with AT net price 10.00 and tax rate 20
- **THEN** the article's AT gross price is 12.00

### Requirement: Net and tax derivation
The system SHALL derive the gross unit price as `net * (1 + rate/100)` with commercial rounding (HALF_UP) to two decimals. Totals of a set of lines SHALL be: gross = sum of gross unit price × quantity; net = sum of `line gross / (1 + rate/100)`, unrounded, rounded once to two decimals; USt = gross − net. USt is therefore never negative and is 0 at rate 0. USt per rate SHALL use the same rule per rate group.

#### Scenario: Net derivation at 20 percent
- **WHEN** an article has net price 10.00 and tax rate 20
- **THEN** the derived gross price is 12.00 and the tax amount is 2.00

#### Scenario: Zero rate
- **WHEN** an article has tax rate 0
- **THEN** gross price equals net price and the tax amount is 0.00

### Requirement: Gross and net display in the portal
Article prices in the company and partner portal SHALL be shown as gross with the label "inkl. USt" and the net value in smaller type below ("netto …").

#### Scenario: Partner catalog shows both values
- **WHEN** a partner opens the article catalog
- **THEN** each article shows the gross price and, below it, the net price

### Requirement: Existing prices are interpreted as gross
On migration, every existing article without a tax rate SHALL receive `taxRatePercent = 20`, and its existing price SHALL be kept unchanged as the gross price.

#### Scenario: Migrating demo data
- **WHEN** the application starts on a database whose articles have no tax rate
- **THEN** all those articles get tax rate 20 and their price values are unchanged

### Requirement: Optional price zone DE
An article MAY have a price zone DE with a net price (up to four decimal places) and a tax rate from 19, 7 and 0 percent; both values SHALL be present or both absent.

#### Scenario: Incomplete DE zone rejected
- **WHEN** the company saves an article with a DE net price but no DE tax rate, or the reverse
- **THEN** the system rejects the save with the German message "Für Deutschland bitte Nettopreis und Steuersatz angeben."

### Requirement: Same totals in every view
The portal order form, the shop cart, the stored order, order details, the printed receipt and the commission basis SHALL all use the totals rule of this capability, so they show identical figures for the same lines.

#### Scenario: Sub-cent net price at rate 0
- **WHEN** 100 pieces of an article with net price 1.0049 and tax rate 0 are ordered
- **THEN** gross and net are 100.00 and USt is 0.00

#### Scenario: Multi-quantity line
- **WHEN** 3 pieces of an article with net price 10.8250 and tax rate 20 are in the cart and then ordered
- **THEN** cart, stored order and receipt all show gross 38.97 (3 × 12.99), net 32.48 and USt 6.49

### Requirement: Existing gross prices converted to net
On migration, every article without a net price SHALL receive the AT net price `gross / (1 + rate/100)` rounded to four decimals. Because four decimals reproduce every two-decimal gross price, the stored gross price SHALL stay unchanged. Existing orders, order totals and commission records SHALL NOT change.

#### Scenario: Migrating a demo article
- **WHEN** the application starts on a database with an article of gross price 12.99, tax rate 20 and no net price
- **THEN** the article gets AT net price 10.8250 and keeps gross price 12.99

### Requirement: Gross edits by an older version reconciled
On every startup the system SHALL find articles whose stored gross price differs from the gross derived from their net price and AT tax rate (possible after a rollback to a version that edits gross prices) and SHALL recompute their net price from the stored gross price, logging each corrected article id.

#### Scenario: Price edited during rollback
- **WHEN** an article has net 10.0000 at 20 percent and an older version changed its gross price to 24.00
- **THEN** after the next startup of this version the article has net price 20.0000 and gross price 24.00
