## MODIFIED Requirements

### Requirement: Stepped order-creation flow
The partner order-creation page SHALL present the order-creation process as a sequence of full-content-area steps, showing exactly one step at a time, instead of a single scrolling page. The application sidebar and topbar SHALL remain visible; only the page content area becomes the wizard.

The step sequence SHALL be: Endkunde wählen → Produkte wählen → Übersicht → Erfolg.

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

## REMOVED Requirements

### Requirement: New-Endkunde creation selects that Endkunde for the order
**Reason**: Pflichtenheft §8.2/BR-07: a new end customer cannot be ordered for before DOI confirmation, so a newly entered customer can no longer become the order's customer in the same flow.
**Migration**: “Neuen Kunden anlegen” opens the creation dialog; the customer becomes selectable after confirmation.

### Requirement: Explicit new customer draft flow
**Reason**: The new-customer step and its draft are removed together with `OrderRequest.newKunde`; customers are saved immediately through the creation dialog to start the DOI.
**Migration**: Use the creation dialog (“Meine Endkunden” or “Neuen Kunden anlegen” in the wizard).
