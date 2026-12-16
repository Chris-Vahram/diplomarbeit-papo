## Why

Company feedback point 13 and the December task plan leave one export outstanding after #95. Chris owns 3C.2. Tobias confirmed 2T complete. #100 stores order snapshots and #101 provides the company overview. FR-10 and the current customer rules do not establish permission for a bulk download.

## What Changes

- Export confirmed portal customers from the filtered company overview, using the scope selected by Chris on 16.12.2026.
- Add a download button in the 3T header as suggested by Tobias.
- Exclude customer import, editing, search, order snapshots, shop changes and other 3T changes. Tobias retains ownership of those workflows.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `data-export` — add an isolated, tenant-scoped XLSX download with explicit data minimisation.

## Impact

Company export endpoint, workbook generation, download action and tests. No database changes. If approved access requires a change to customer visibility rules, agree that change with Tobias before implementation.
