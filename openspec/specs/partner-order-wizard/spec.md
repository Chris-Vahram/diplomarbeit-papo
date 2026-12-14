# partner-order-wizard Specification

## Purpose
Guided order creation in steps (end customer, articles, overview) with checkpoint progress, back-navigation without data loss, per-step validation and completion feedback.
## Requirements
### Requirement: Stepped order-creation flow
The partner order-creation page SHALL present the order-creation process as a sequence of full-content-area steps, showing exactly one step at a time, instead of a single scrolling page. The application sidebar and topbar SHALL remain visible; only the page content area becomes the wizard.

The step sequence SHALL be: Endkunde wählen → Produkte wählen → Übersicht → Bestätigung → Erfolg.

#### Scenario: Partner opens the new-order page
- **WHEN** a partner navigates to the new-order page
- **THEN** the system shows only the "Endkunde wählen" step, with the sidebar and topbar still visible

#### Scenario: Selected Endkunde leads to article selection
- **WHEN** a partner selects a confirmed existing Endkunde on the "Endkunde wählen" step and advances
- **THEN** the system shows the "Produkte wählen" step next

### Requirement: Progress bar with checkpoints
The wizard SHALL show a horizontal progress bar above the step content, with one checkpoint per step in the sequence.

#### Scenario: Checkpoint reflects current step
- **WHEN** the partner is on the "Produkte wählen" step
- **THEN** the progress bar highlights the "Produkte wählen" checkpoint as current and marks "Endkunde wählen" as completed

### Requirement: Checkpoint-based back-navigation without data loss
The partner SHALL be able to return to any already-visited step by clicking its checkpoint on the progress bar. Navigating backward or forward between steps SHALL NOT discard previously entered data (Endkunde selection, cart contents).

#### Scenario: Jump back to an earlier step
- **WHEN** the partner is on the "Übersicht" step and clicks the "Produkte wählen" checkpoint
- **THEN** the system shows the "Produkte wählen" step with the cart contents exactly as the partner left them

#### Scenario: Forward-skip past an incomplete step is blocked
- **WHEN** the partner has not yet completed the current step's required data
- **THEN** the system does not allow navigating to a later, not-yet-visited step, whether via a "Weiter" action or a checkpoint click

### Requirement: Per-step validation gates progression
Each step SHALL validate its own required data before allowing the partner to advance to the next step. "Endkunde wählen" requires a selected, DOI-confirmed existing Endkunde. "Produkte wählen" requires at least one product in the cart.

#### Scenario: Cannot advance from Produkte wählen with an empty cart
- **WHEN** the partner is on "Produkte wählen" with no products added
- **THEN** the system does not allow advancing to "Übersicht"

#### Scenario: Cannot advance from Endkunde wählen without a valid selection
- **WHEN** the partner is on "Endkunde wählen" without a selected confirmed Endkunde
- **THEN** the system does not allow advancing to "Produkte wählen"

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

### Requirement: Completion feedback with reduced-motion fallback
The wizard SHALL show a brief completion animation on the progress bar when a step is finished, and a celebratory animation on the "Erfolg" step after a successful order. When the browser reports a `prefers-reduced-motion: reduce` preference, these animations SHALL be skipped or reduced to a non-animated equivalent that still conveys completion/success.

#### Scenario: Step completion animation
- **WHEN** the partner successfully advances past a step
- **THEN** that step's checkpoint shows a brief completion animation (e.g. a checkmark)

#### Scenario: Success celebration
- **WHEN** the order is successfully placed and the "Erfolg" step is shown
- **THEN** the system plays a celebratory animation (e.g. confetti) alongside the order confirmation

#### Scenario: Reduced motion is respected
- **WHEN** the browser/OS reports `prefers-reduced-motion: reduce`
- **THEN** the system does not play the step-completion or success animations, showing their non-animated completion state instead

### Requirement: Restart after success
From the "Erfolg" step, the partner SHALL be able to start a new order, which resets the wizard to the "Endkunde wählen" step with empty state. The "Erfolg" step SHALL NOT offer backward navigation to earlier steps.

#### Scenario: Starting a new order after success
- **WHEN** the partner clicks "Neue Bestellung" on the "Erfolg" step
- **THEN** the system resets to the "Endkunde wählen" step with no Endkunde selected and an empty cart

#### Scenario: No back-navigation from Erfolg
- **WHEN** the partner is on the "Erfolg" step
- **THEN** the progress bar does not offer a way to navigate back to a previous step

### Requirement: Searchable own customer selection
The first partner order step SHALL provide a labelled customer search, explicit selection and a “Neuen Kunden anlegen” button. Search SHALL match own customers by first name, last name or address without case sensitivity. Matching entries SHALL show name, address and, for unconfirmed customers, their DOI status. Customers without DOI confirmation SHALL NOT be selectable. No result SHALL be selected automatically. The “Neuen Kunden anlegen” button SHALL open the end-customer creation dialog of `customer-management`; a customer created there SHALL appear in the list as not yet selectable together with the German notice „Kunde angelegt. Bestellung erst nach Bestätigung der E-Mail möglich.“, and the cart SHALL stay unchanged.

#### Scenario: Search identifies a customer
- **WHEN** the partner searches for part of a name or address
- **THEN** only matching own customers are listed, including matches beyond the first twenty entries

#### Scenario: Empty search and no match
- **WHEN** the search is empty
- **THEN** all own loaded customers are offered without automatic selection
- **AND** a search with no matches shows “Keine Endkunden gefunden” while the new-customer button remains available

#### Scenario: Filter hides selected entry
- **WHEN** a changed search excludes the current local selection
- **THEN** that selection is cleared and advancing requires a new explicit selection

#### Scenario: Keyboard selection
- **WHEN** the partner operates search, selection and actions by keyboard
- **THEN** every control has a visible label and the partner can complete the step without a pointer

#### Scenario: Unconfirmed customer listed but not selectable
- **WHEN** the list contains a customer in `DOI_OFFEN` or `DOI_ABGELAUFEN`
- **THEN** the entry shows its status and cannot be selected

#### Scenario: New customer created from the wizard
- **WHEN** the partner creates a customer via “Neuen Kunden anlegen”
- **THEN** the customer is saved with `DOI_OFFEN`, appears as not selectable with the German notice, and the cart is unchanged

### Requirement: Customer context remains visible in ordering
After a valid customer selection the wizard SHALL show “Neue Bestellung für <name>” and label the article-step order panel “Bestellung für <name>”. The name SHALL contain the optional first name followed by the last name, rendered as safe text. Without a confirmed valid customer the main heading SHALL remain “Neue Bestellung”.

#### Scenario: Existing customer selected
- **WHEN** the partner confirms an existing confirmed customer
- **THEN** both applicable headings identify that customer

#### Scenario: Customer changes or wizard restarts
- **WHEN** the customer changes
- **THEN** headings update to the active customer without retaining the previous name
- **AND** starting a fresh order restores the neutral heading

#### Scenario: Special characters and missing first name
- **WHEN** the customer has no first name or contains HTML-like text or umlauts
- **THEN** the heading displays the available name as literal text with no empty-name artifact

### Requirement: Catalog precedes order panel
The article step SHALL show the catalog on the left and order panel on the right on desktop, and the catalog before the order panel on mobile. Keyboard and reading order SHALL agree with the visual order. Totals and continuation controls SHALL remain reachable.

#### Scenario: Responsive ordering panels
- **WHEN** the partner uses the article step at desktop and mobile widths
- **THEN** catalog and order panel follow the specified order without overlap or inaccessible totals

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
