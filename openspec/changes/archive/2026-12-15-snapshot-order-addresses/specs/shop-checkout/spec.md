## MODIFIED Requirements

### Requirement: Checkout form
The checkout SHALL require Nachname, street, postal code, city, country and e-mail, and SHALL offer first name and phone as optional fields. The country SHALL be a selection of „Österreich“ and „Deutschland“, preselected „Österreich“, stored as `AT`/`DE`; the server SHALL reject any other value with 400 „Bitte ein gültiges Land wählen.“ It SHALL show the order summary, the payment note "Die Rechnung erhalten Sie mit der Lieferung." and a submit button labelled "Zahlungspflichtig bestellen".

#### Scenario: Missing e-mail
- **WHEN** a visitor submits without e-mail
- **THEN** the form shows "Bitte eine E-Mail-Adresse angeben." and nothing is sent

#### Scenario: Country selection
- **WHEN** a visitor chooses „Deutschland“ and orders
- **THEN** the shop customer and the order store the country `DE`, and the order still uses price zone `AT`

#### Scenario: Other country sent to the API
- **WHEN** a checkout request contains the country "Schweiz"
- **THEN** the request is rejected with 400 „Bitte ein gültiges Land wählen.“ and no order is stored
