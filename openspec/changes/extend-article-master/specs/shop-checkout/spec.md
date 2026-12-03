## MODIFIED Requirements

### Requirement: Shop cart
Visitors SHALL add articles of the public catalogue to a cart, change quantities and remove lines. The cart SHALL be stored in the browser per shop and show gross line totals, the gross total and the contained USt per rate, computed from the article net and gross prices with the totals rule of the article-tax capability, so that cart, stored order and receipt show identical figures.

#### Scenario: Cart survives reload
- **WHEN** a visitor adds an article and reloads the page
- **THEN** the cart still contains the article

#### Scenario: Article no longer available
- **WHEN** an article in the cart becomes unavailable or is no longer enabled
- **THEN** the cart marks the line "Nicht mehr verfügbar" and excludes it from checkout

#### Scenario: Cart matches the stored order
- **WHEN** a visitor orders 3 pieces of an article with net 10.8250 at 20 percent
- **THEN** the cart, the order confirmation and the printable receipt all show gross 38.97 and USt 6.49
