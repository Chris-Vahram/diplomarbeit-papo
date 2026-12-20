## MODIFIED Requirements

### Requirement: Asset ownership and deletion
Shop images SHALL belong to exactly one shop and SHALL only be referenced by that shop's blocks. The partner SHALL delete unused images; deleting an image used in the shop draft or in any kept shop snapshot (live or previous) SHALL be refused with the list of pages using it. The library SHALL show the same use. The public shop SHALL deliver a shop image only while an online page of the live snapshot shows it.

#### Scenario: Image in use
- **WHEN** the partner deletes an image used on the Startseite of the live snapshot
- **THEN** the system refuses and names "Startseite"

#### Scenario: Draft-only image
- **WHEN** an image is used only in the draft of the Startseite
- **THEN** the library shows "Verwendet auf: Startseite", deleting it is refused, and the public image URL returns 404

#### Scenario: Image only in previous snapshot
- **WHEN** an image is used only in the previous snapshot
- **THEN** deleting it is refused with "Wird im vorherigen Stand verwendet." and the public image URL returns 404
