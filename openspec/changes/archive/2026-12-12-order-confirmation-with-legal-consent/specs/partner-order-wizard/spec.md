## MODIFIED Requirements

### Requirement: Explicit order review instruction
The review step SHALL display “Bitte Bestellung überprüfen und kostenpflichtig aufgeben”. Below it, the review step SHALL show the order confirmation block defined in `order-legal-confirmation` (address, cart, notice, three mandatory checkboxes). „Bestellung aufgeben“ SHALL stay disabled until all three checkboxes are ticked; the loading state and duplicate-submission guard SHALL remain unchanged; no payment processing is introduced. Going back to an earlier step and returning SHALL keep the cart but untick all three checkboxes. When the server answers 409 because legal texts changed, the step SHALL reload the texts, untick checkboxes 2 and 3, keep the cart and show the server message.

#### Scenario: Review before submission
- **WHEN** the partner reaches the review step
- **THEN** the exact review instruction, the confirmation block and a disabled „Bestellung aufgeben“ are displayed

#### Scenario: All confirmations ticked
- **WHEN** the partner ticks all three checkboxes
- **THEN** „Bestellung aufgeben“ becomes usable

#### Scenario: Return to the review
- **WHEN** the partner goes back to the article step and returns to the review
- **THEN** the cart is unchanged and all three checkboxes are unticked

#### Scenario: Legal texts changed during review
- **WHEN** the submission is answered with 409
- **THEN** the review stays open with the new links, checkboxes 2 and 3 unticked and the message „Die Rechtstexte wurden geändert, bitte neu bestätigen.“
