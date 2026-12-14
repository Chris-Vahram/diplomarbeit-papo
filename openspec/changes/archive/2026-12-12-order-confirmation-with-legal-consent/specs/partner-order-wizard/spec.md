## RENAMED Requirements

- FROM: `### Requirement: Order submission on the Übersicht step`
- TO: `### Requirement: Order submission on the Bestätigung step`

## MODIFIED Requirements

### Requirement: Stepped order-creation flow
The partner order-creation page SHALL present the order-creation process as a sequence of full-content-area steps, showing exactly one step at a time, instead of a single scrolling page. The application sidebar and topbar SHALL remain visible; only the page content area becomes the wizard.

The step sequence SHALL be: Endkunde wählen → Produkte wählen → Übersicht → Bestätigung → Erfolg.

#### Scenario: Partner opens the new-order page
- **WHEN** a partner navigates to the new-order page
- **THEN** the system shows only the "Endkunde wählen" step, with the sidebar and topbar still visible

#### Scenario: Selected Endkunde leads to article selection
- **WHEN** a partner selects a confirmed existing Endkunde on the "Endkunde wählen" step and advances
- **THEN** the system shows the "Produkte wählen" step next

### Requirement: Order submission on the Bestätigung step
The "Bestellung aufgeben" action SHALL be on the "Bestätigung" step; "Übersicht" only reviews address and cart and advances with "Weiter". While the order-submission request is in flight, the system SHALL show an inline loading state on the submit control and prevent duplicate submission. On success, the system SHALL advance to the "Erfolg" step; on failure, the system SHALL remain on "Bestätigung" with an error shown and the submit control usable again once all three confirmations are ticked.

#### Scenario: Successful submission advances to Erfolg
- **WHEN** the partner clicks "Bestellung aufgeben" on the "Bestätigung" step and the order is created successfully
- **THEN** the system shows an inline loading state during the request, then shows the "Erfolg" step

#### Scenario: Failed submission stays on Bestätigung
- **WHEN** the partner clicks "Bestellung aufgeben" and the request fails
- **THEN** the system shows an error message, remains on "Bestätigung", and re-enables "Bestellung aufgeben"

#### Scenario: Duplicate submission is prevented
- **WHEN** an order-submission request is already in flight
- **THEN** the system ignores additional "Bestellung aufgeben" activations until the request completes

### Requirement: Explicit order review instruction
The "Übersicht" step SHALL show the billing and delivery address („Rechnungs- und Lieferadresse“) and the full cart with "Weiter" to the "Bestätigung" step. The "Bestätigung" step SHALL show a recap of address and cart, the order confirmation block defined in `order-legal-confirmation` (notice, three mandatory checkboxes), the instruction “Bitte Bestellung überprüfen und kostenpflichtig aufgeben” and „Bestellung aufgeben“. „Bestellung aufgeben“ SHALL stay disabled until all three checkboxes are ticked; the loading state and duplicate-submission guard SHALL remain unchanged; no payment processing is introduced. Leaving the "Bestätigung" step and returning SHALL keep the cart but untick all three checkboxes. When the server answers 409 because legal texts changed, the step SHALL reload the texts, untick checkboxes 2 and 3, keep the cart and show the server message.

#### Scenario: Confirmation step before submission
- **WHEN** the partner advances from "Übersicht" to "Bestätigung"
- **THEN** the recap, the confirmation block, the exact instruction and a disabled „Bestellung aufgeben“ are displayed

#### Scenario: All confirmations ticked
- **WHEN** the partner ticks all three checkboxes
- **THEN** „Bestellung aufgeben“ becomes usable

#### Scenario: Return to the confirmation step
- **WHEN** the partner goes back to an earlier step and returns to "Bestätigung"
- **THEN** the cart is unchanged and all three checkboxes are unticked

#### Scenario: Legal texts changed during confirmation
- **WHEN** the submission is answered with 409
- **THEN** the "Bestätigung" step stays open with the new links, checkboxes 2 and 3 unticked and the message „Die Rechtstexte wurden geändert, bitte neu bestätigen.“
