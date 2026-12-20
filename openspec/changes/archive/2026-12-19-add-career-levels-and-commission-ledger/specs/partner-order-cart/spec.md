## MODIFIED Requirements

### Requirement: Cart with live totals and commission preview

The partner order page SHALL provide a cart to which products are added. The cart SHALL show one line per product with its quantity (adjustable, minimum 1), unit price, PP and QP, and line total, and SHALL let the partner change a quantity or remove a line. The cart SHALL show the running order total (Gesamtwert), total PP, total QP and a provisional commission preview, all computed in integer cents; the commission preview SHALL be the sum of PP × quantity × the partner's rate for each line's commission model, rounded half-up per line, so it equals the booked commission to the cent. An empty cart SHALL show a German empty-state message.

#### Scenario: Add products and see the total
- **WHEN** the partner adds two products to the cart and sets quantities
- **THEN** each line shows its line total, PP and QP, and the cart shows the summed Gesamtwert, PP, QP and a commission preview labelled „vorläufig“, updating immediately as quantities change

#### Scenario: Remove a line
- **WHEN** the partner removes a cart line
- **THEN** the Gesamtwert, PP, QP and commission preview drop by that line's contribution immediately

#### Scenario: Commission preview matches the backend
- **WHEN** a line's PP × rate rounds at the cent boundary
- **THEN** the previewed commission equals the commission booked for the created order
