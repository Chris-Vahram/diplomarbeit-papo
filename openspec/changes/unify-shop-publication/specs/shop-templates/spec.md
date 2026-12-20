## MODIFIED Requirements

### Requirement: First-time shop setup
When a partner opens the builder for a shop that has not been set up yet, the builder SHALL first offer a style choice ("Shop einrichten") built from the Startseite templates. Choosing a style SHALL set Startseite, Artikelübersicht and Artikeldetail from that style's templates and the design from its theme suggestion in the shop draft only; the live snapshot SHALL stay unchanged. "Überspringen" SHALL keep the default content. Either answer SHALL mark the shop as set up; closing the dialog without an answer SHALL show it again next time. A shop counts as not set up while it has no recorded setup and neither a saved page, a saved design nor a free page.

#### Scenario: Partner picks a style
- **WHEN** a partner opens the builder of a new shop and chooses „Handwerk“
- **THEN** the three mandatory pages and the design of the draft show the „Handwerk“ templates, the live snapshot is unchanged and the dialog does not appear again

#### Scenario: Shop edited before
- **WHEN** a partner whose shop already has a saved page opens the builder
- **THEN** no setup dialog is shown

#### Scenario: Setup twice
- **WHEN** a setup request arrives for a shop that is already set up
- **THEN** the server refuses it and nothing changes
