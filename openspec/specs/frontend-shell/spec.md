# frontend-shell Specification

## Purpose
Define frontend bootstrap behavior that keeps shared Web Components reliable across direct loads, reloads, and in-app navigation.
## Requirements
### Requirement: Shared components are registered before any page renders

The frontend SHALL register all shared Web Components (including `<data-table>`) before the router mounts the first page, so that pages always assign properties to upgraded elements and never hit custom-element property shadowing.

#### Scenario: Direct URL load of a list page

- **WHEN** a user opens a list route (e.g. `#/partner/customers` or `#/partner/orders`) via direct URL entry, bookmark, or hard reload (F5)
- **THEN** the page renders its complete table — column headers, cell contents, filters, and search — identical to the result of SPA navigation

#### Scenario: SPA navigation remains unchanged

- **WHEN** a user navigates between pages via the sidebar without a full page load
- **THEN** list pages continue to render completely (no regression from the bootstrap-ordering change)

### Requirement: Partner company name in portal navigation
The partner portal SHALL show “Partnerportal der Firma <name>” in its left portal label using the authenticated partner's own profile name. The name SHALL be rendered as text and SHALL NOT act as an authorization source or a verified legal identity.

#### Scenario: Own partner name is shown
- **WHEN** a partner's profile loads successfully
- **THEN** the left portal label shows that partner's company name

#### Scenario: Logout or stale response
- **WHEN** a profile request completes after logout, a session change or a superseding navigation
- **THEN** the old response does not restore a former partner's name

#### Scenario: Profile cannot be displayed safely
- **WHEN** loading fails or the response belongs to an outdated session
- **THEN** the label stays neutral and a German message offers a read-only retry without showing a previous name

#### Scenario: Name contains markup
- **WHEN** the own profile name contains HTML-like text or German special characters
- **THEN** the characters are displayed as text without execution or broken layout

### Requirement: Company article navigation is grouped

The company area SHALL expose one primary navigation entry named „Artikelverwaltung“. Article-category management SHALL NOT appear as a separate primary navigation entry. Partner navigation SHALL use the possessive entries „Meine Endkunden“ and „Meine Artikel“.

#### Scenario: Company opens navigation
- **WHEN** a company user views the sidebar
- **THEN** one primary entry „Artikelverwaltung“ is shown
- **AND** no separate primary entry „Artikelkategorien“ is shown

#### Scenario: Partner opens navigation
- **WHEN** a partner views the sidebar
- **THEN** the entries „Meine Endkunden“ and „Meine Artikel“ are shown instead of „Endkunden“ and „Artikel“
- **AND** the partner article page title reads „Meine Artikel“

### Requirement: Partner navigation includes "Mein Webshop"
The partner sidebar SHALL contain the item "Mein Webshop", which opens the partner's shop area.

#### Scenario: Navigation item visible
- **WHEN** a partner is logged in
- **THEN** the sidebar shows "Mein Webshop" and selecting it opens the shop status page

### Requirement: Portal is served under /portal/
The internal portal SHALL be served under `/portal/` with its existing hash routes (e.g. `/portal/#/login`, `/portal/#/partner/dashboard`). `/portal` without trailing slash SHALL redirect to `/portal/`. The portal's document title SHALL use the prefix „PAPO“ instead of „Partnerportal“. Former `/#/…` links are not forwarded.

#### Scenario: Direct portal entry
- **WHEN** a user opens `/portal/` without a session
- **THEN** the portal login is shown

#### Scenario: Missing trailing slash
- **WHEN** a user opens `/portal`
- **THEN** the browser is redirected to `/portal/`

#### Scenario: Page title
- **WHEN** a logged-in partner opens the dashboard
- **THEN** the document title starts with „PAPO“

### Requirement: Explicit logout returns to the landing page
An explicit logout from the profile menu SHALL clear the session and open the landing page at `/`. An ended session caused by an expired or rejected refresh token SHALL keep routing to the portal login.

#### Scenario: User logs out
- **WHEN** a user selects „Abmelden“ in the profile menu
- **THEN** the session is cleared and the landing page at `/` is shown

#### Scenario: Session expires during work
- **WHEN** a protected request fails because the session can no longer be refreshed
- **THEN** the user is routed to `/portal/#/login`, not to the landing page

### Requirement: Login page without demo credentials
The login page SHALL NOT display demo login names or passwords. It SHALL show a link „Was ist PAPO?“ to the landing page and a hint recommending to bookmark `paportal.at/portal`. The bookmark hint SHALL be dismissible; the dismissal SHALL be remembered in the browser, and the login page SHALL work normally when browser storage is unavailable.

#### Scenario: Login page content
- **WHEN** a visitor opens `/portal/#/login`
- **THEN** no demo credentials are shown
- **AND** a link „Was ist PAPO?“ leads to `/`

#### Scenario: Dismiss the bookmark hint
- **WHEN** a visitor dismisses the bookmark hint and later opens the login page again in the same browser
- **THEN** the hint stays hidden

#### Scenario: Storage blocked
- **WHEN** browser storage throws or is empty
- **THEN** the login form works and the hint is simply shown again

### Requirement: Company navigation includes „Endkunden“
The company sidebar SHALL contain the primary entry „Endkunden“ linking to `#/company/customers`, placed directly after „Partnerverwaltung“. The partner sidebar SHALL keep „Meine Endkunden“.

#### Scenario: Company opens navigation
- **WHEN** a company user views the sidebar
- **THEN** the entry „Endkunden“ appears directly after „Partnerverwaltung“ and opens the end-customer overview

#### Scenario: Partner navigation unchanged
- **WHEN** a partner views the sidebar
- **THEN** no entry „Endkunden“ is shown and „Meine Endkunden“ remains

