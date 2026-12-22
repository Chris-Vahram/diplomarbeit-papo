## Why

Partner staff share one login. For a confirmed instruction the portal therefore stores a typed name, which does not show who confirmed it (P4). Several logins per partner already work, but a login has no person.

## What Changes

- The company enters the person's name when it links a partner login. A login without a name stays a shared login.
- With a personal login the confirmation of an instruction takes the name from the login. With a shared login the name is typed as today and the case shows „Person nicht nachgewiesen“.
- The company can correct a name; confirmed instructions keep the name of that time.
- First of four steps. Audit log, admin/employee roles and invitations by e-mail follow as separate changes.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `partner-management`: person name on a partner login.
- `customer-instruction`: person of a confirmation from a personal login.

## Impact

`PartnerLogin` and its dialog, partner instruction API and both instruction pages. Nullable columns only. No change in Keycloak: the operator creates users as today. Instructions run in development and test mode only, so the benefit for instructions is not live yet.
