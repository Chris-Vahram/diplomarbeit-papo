## MODIFIED Requirements

### Requirement: Theme draft and publication
The theme SHALL be part of the shop draft and of the shop snapshots defined in `shop-publication` and SHALL NOT be published on its own. Publishing the shop SHALL apply the draft theme to all pages of the new live snapshot; block overrides SHALL be preserved.

#### Scenario: Publishing the shop updates the theme
- **WHEN** the shop is published with a changed draft theme
- **THEN** every online page renders with the new theme, and blocks with overrides keep their overridden colours

#### Scenario: No separate design publication
- **WHEN** a request tries to publish only the theme
- **THEN** the endpoint does not exist and the live theme stays unchanged
