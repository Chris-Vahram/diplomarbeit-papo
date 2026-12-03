## MODIFIED Requirements

### Requirement: Gross price and tax rate per article
Each article SHALL store its unit price as a net amount (excluding USt) per price zone together with the tax rate of that zone. Price zone AT SHALL be required with allowed tax rates 20, 13, 10 and 0 percent and default 20 percent. Price zone DE SHALL be optional; when present it SHALL have both a net price and a tax rate from 19, 7 and 0 percent. The gross unit price of zone AT SHALL be derived from its net price and kept with the article for all places that show or charge gross prices.

#### Scenario: New article gets default tax rate
- **WHEN** the company creates an article with an AT net price and no tax rate
- **THEN** the system stores the article with AT tax rate 20

#### Scenario: Invalid tax rate rejected
- **WHEN** the company saves an article with an AT tax rate outside 20, 13, 10, 0 or a DE tax rate outside 19, 7, 0
- **THEN** the system rejects the save with the German message "Bitte einen gültigen Steuersatz wählen."

#### Scenario: Incomplete DE zone rejected
- **WHEN** the company saves an article with a DE net price but no DE tax rate, or the reverse
- **THEN** the system rejects the save with the German message "Für Deutschland bitte Nettopreis und Steuersatz angeben."

#### Scenario: Gross derived from net
- **WHEN** the company saves an article with AT net price 10.00 and tax rate 20
- **THEN** the article's AT gross price is 12.00

### Requirement: Net and tax derivation
The system SHALL derive the gross unit price as `net * (1 + rate/100)` with commercial rounding (HALF_UP) to two decimals. Order totals SHALL be computed as: gross total = sum of gross unit price × quantity, net total = sum of net unit price × quantity, tax = gross total − net total, so that net plus tax always equals gross.

#### Scenario: Net derivation at 20 percent
- **WHEN** an article has net price 10.00 and tax rate 20
- **THEN** the derived gross price is 12.00 and the tax amount is 2.00

#### Scenario: Zero rate
- **WHEN** an article has tax rate 0
- **THEN** gross price equals net price and the tax amount is 0.00

#### Scenario: Rounded gross per piece
- **WHEN** an order contains 3 pieces of an article with net price 10.83 and tax rate 20
- **THEN** the gross total is 3 × 13.00 = 39.00, the net total is 32.49 and the tax is 6.51

## ADDED Requirements

### Requirement: Existing gross prices converted to net
On migration, every article without a net price SHALL receive the AT net price derived from its stored gross price and tax rate, rounded to two decimals, and its gross price SHALL then be derived again from that net price. Existing orders, order totals and commission records SHALL NOT change.

#### Scenario: Migrating a demo article
- **WHEN** the application starts on a database with an article of gross price 12.00, tax rate 20 and no net price
- **THEN** the article gets AT net price 10.00 and keeps gross price 12.00

#### Scenario: Rounding difference on migration
- **WHEN** an article has gross price 12.99 and tax rate 20 and no net price
- **THEN** it gets net price 10.83 and gross price 13.00, and orders already containing it keep 12.99 as their gross snapshot
