# specialist-areas Specification

## Purpose

Company-managed Fachbereich catalog (code, name, active) and its optional assignment to articles.

## Requirements

### Requirement: Company manages Fachbereiche
The company SHALL be able to list, create, rename, activate and deactivate its own Fachbereiche. Each Fachbereich SHALL have a code (1 to 10 letters or digits, stored in upper case) and a name. Codes and names SHALL be unique case-insensitively within the company; another company MAY use the same code. Fachbereich routes SHALL be company-only and scoped to the own company.

#### Scenario: Create Fachbereich
- **WHEN** the company creates a Fachbereich with code "el" and name "Elektro"
- **THEN** it is stored with code "EL" and appears in the list

#### Scenario: Duplicate code
- **WHEN** the company creates a Fachbereich with a code that already exists in the company
- **THEN** the request is rejected with "Dieses Kürzel ist bereits vergeben."

#### Scenario: Same code in another company
- **WHEN** company B creates Fachbereich "EL" while company A has "EL"
- **THEN** it is stored for company B

#### Scenario: Foreign Fachbereich
- **WHEN** a company user renames or deactivates a Fachbereich of another company
- **THEN** the request returns 404 without change

#### Scenario: Partner cannot manage
- **WHEN** a partner or an unauthenticated user calls the Fachbereich endpoints
- **THEN** the request is rejected according to the existing authentication and role policy

### Requirement: Fachbereich assigned to articles
An article SHALL reference at most one Fachbereich of its own company; no reference means "kein Fachbereich". New assignments SHALL require an active Fachbereich of the same company and SHALL be protected against concurrent deactivation. Deactivating a Fachbereich SHALL keep existing assignments. The company article form SHALL offer the active Fachbereiche plus "Kein Fachbereich", and the article list SHALL show the Fachbereich code.

#### Scenario: Assign Fachbereich
- **WHEN** the company saves an article with Fachbereich "EL"
- **THEN** the article list shows "EL" for that article

#### Scenario: Fachbereich of another company
- **WHEN** an article request references the id of another company's Fachbereich
- **THEN** the save is rejected with "Fachbereich nicht gefunden." and the article is unchanged

#### Scenario: Inactive Fachbereich rejected for new assignment
- **WHEN** the company assigns a deactivated Fachbereich to an article that does not have it yet
- **THEN** the save is rejected with "Fachbereich ist deaktiviert."

#### Scenario: Deactivation keeps assignment
- **WHEN** a Fachbereich assigned to articles is deactivated
- **THEN** those articles still show it

### Requirement: Fachbereich management reachable from article management
The company SHALL manage Fachbereiche on the existing category management screen reached through "Kategorien verwalten", in a separate section "Fachbereiche".

#### Scenario: Open Fachbereich management
- **WHEN** a company user activates "Kategorien verwalten" in article management
- **THEN** the screen shows the article categories and a section "Fachbereiche"
