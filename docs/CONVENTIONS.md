# Conventions — Partnerportal

## Backend (Quarkus, Java)

### Package layout
One package per capability under `at.papo.partnerportal`, each layered `resource` (REST) -> `service` (business rules) -> entity/repository (Panache):

```
at.papo.partnerportal.partner        # Partner CRUD, commissionPercent, active flag
at.papo.partnerportal.business       # CompanyProfile and shared business-tax validation
at.papo.partnerportal.product        # Product CRUD, availability
at.papo.partnerportal.enablement     # ProductEnablement (partner x product)
at.papo.partnerportal.customer       # Kunde
at.papo.partnerportal.order          # Order, OrderItem, status workflow, confirmations
at.papo.partnerportal.commission     # CommissionRecord
at.papo.partnerportal.dashboard      # Partner dashboard aggregation
at.papo.partnerportal.importer       # Excel/CSV import
at.papo.partnerportal.security       # Keycloak/Partner linking, role checks shared across capabilities
```

Within a capability package: `XxxResource` (REST), `XxxService` (logic), `Xxx` (Panache entity), `XxxRepository` only if repository pattern is needed over active-record.

### REST paths
- Company-facing: `/api/company/<resource>` (e.g. `/api/company/partners`, `/api/company/products`)
- Partner-facing: `/api/partner/<resource>` (e.g. `/api/partner/orders`, `/api/partner/dashboard`)
- Shared/no role prefix only for truly role-agnostic reads (none expected in MVP — prefer explicit prefixes for FR-20 clarity).
- Public shop (B-01): `/api/shop/{kennung}/…` is the **only** unauthenticated namespace. Its resources are `@PermitAll` and carry `@PublicShopEndpoint`, which binds the per-IP rate limit (429) and `X-Robots-Tag: noindex`. The partner is resolved server-side from the identifier; responses expose only what the shop needs (no partner number, commission or customer data; the only partner contact data is the business contact name, e-mail and phone for the legal footer, add-shop-legal-consent); unknown and offline shops return the same 404. No portal endpoint may be reachable from there. The deployment switch `papo.shop.public-enabled` (`SHOP_PUBLIC_ENABLED`, default false in prod) must gate every public shop read; while false, every shop answers like an offline one.
- Public DOI confirmation (`add-customer-double-opt-in`): `/api/public/doi/*` is the second unauthenticated namespace. POST only (token in the body, never in a URL), `@PermitAll` with `@PublicShopEndpoint` (rate limit, noindex), and deliberately independent of `papo.shop.public-enabled`. Unknown, used and expired tokens give the same 404; responses carry no end-customer data.
- Public legal text versions (`order-confirmation-with-legal-consent`): `GET /api/public/legal-texts/{kind}/{version}` is the third unauthenticated namespace. Read-only, `@PermitAll` with `@PublicShopEndpoint`, independent of `papo.shop.public-enabled`; unknown versions give 404, no personal data.
- Shared by both roles: `GET /api/order-confirmation-texts` (`@RolesAllowed({"partner", "company"})`); the company is resolved from the login only.
- Standard REST verbs: `GET` (list/read), `POST` (create), `PUT` (update), no `DELETE` unless a capability spec calls for it.

### Access control
Every resource method annotated `@RolesAllowed("company")` or `@RolesAllowed("partner")` — no unannotated protected endpoints (FR-20). Sole exception: the public shop namespace above (`@PermitAll`, listed explicitly in `application.properties`). Company endpoints scope every read and write to the caller's company via `security/CurrentCompany.resolve()` (OIDC subject bound in `CompanyLogin`; foreign ids answer 404 like missing ones). Partner-scoped endpoints additionally filter by the caller's linked `Partner` id server-side (resolved via `security/CurrentPartner.resolve()` from the OIDC subject bound in `PartnerLogin`), never trust a client-supplied partner id.

### Data conventions
- **Money** (product price, unit-price snapshot, order value, commission basis/value, `commissionPercent`): `java.math.BigDecimal`, mapped to `numeric` — never `double`/`float`.
- **Business tax identity**: country is ISO-3166-1 alpha-2; type is `VAT_ID` or
  `NATIONAL_TAX_ID`; values are normalized (trim + uppercase) and syntactically
  validated by the shared business validator. No register/VIES confirmation.
- **`Order` entity maps to table `orders`** via `@Table(name = "orders")` — `ORDER` is a reserved SQL word in PostgreSQL and breaks schema generation otherwise.
- Timestamps: `java.time` types (`LocalDate`/`Instant`), never `java.util.Date`.
- Schema: Hibernate auto-generation (no Flyway). dev/test = `drop-and-create` + programmatic seed (`at.papo.partnerportal.seed.DemoDataSeeder`, unconditional under dev/test `LaunchMode`); prod/demo = `update`, no auto-seed by default — opt-in only via `SEED_DEMO_DATA` (`papo.seed-demo-data`), see `docs/DEPLOYMENT.md`.

## Frontend (native Web Components)

### Naming
- Custom element tag names: kebab-case, capability-first: `<partner-list-page>`, `<product-form-modal>`.
- Shared/reusable components live in `frontend/src/components/`: `data-table`, `form-field`, `modal-dialog`, `toast-notice`, `status-badge`, `metric-card`.
- Page-level components (one per route) live in `frontend/src/pages/`, named `<area>-<thing>-page.js` (e.g. `company-dashboard-page.js`, `partner-order-page.js`).

### Structure
```
frontend/
  index.html          # shell: header, #app-root mount point, #toast-root
  src/
    lib/               # router.js, auth.js, api.js — no UI, no framework
    components/        # shared Web Components, reused across company/partner areas
    pages/             # one Custom Element per route
    styles/            # base.css — shared tokens + component styles
    shop/              # public shop entry modules (shop-app.js, shop.css)
  shop.html            # public shop entry, served for /shop/<kennung>
```

The public shop (`shop.html` + `src/shop/`) is a separate entry: it must not import
portal modules (`lib/auth.js`, `lib/api.js`, `router.js`, `pages/*`) or `base.css`,
reads no stored tokens and calls only `/api/shop/*`. `lib/config.js` (base URLs only,
no imports) is the one shared module. Caddy (prod) and
`tools/dev_frontend_server.py` (dev) both rewrite `/shop/*` to `shop.html`.

### Routing
`src/lib/router.js` is a minimal hash router (`#/company/dashboard`, `#/partner/dashboard`, ...). Each route declares its required role; the router redirects unauthenticated/wrong-role access to `/login` or the caller's own dashboard (FR-20 deep-link protection is enforced again server-side — the frontend guard is UX only, not the security boundary).

### State
No global store. Each page component fetches its own data via `apiFetch()` (`src/lib/api.js`) on `connectedCallback`. Keep state local to the component instance.

### Components
Light DOM (no Shadow DOM) — keeps `base.css` reusable across all components without per-component style duplication, acceptable trade-off for a small non-public component set.

## Cross-cutting

- **Environments:** dev + demo run against the docker-compose Keycloak (:8081) and PostgreSQL (:5432); Quarkus Dev Services containers are used by tests only. Never mix the two Keycloaks — their token issuers differ. How to run everything: `docs/SETUP.md`.
- Company vs partner areas are visually distinct: company screens get `.area--company` (blue accent), partner screens `.area--partner` (green accent) — see `base.css`.
- Validation/error messages: German, plain language, no raw stack traces or HTTP codes shown to the user.
- Commit realm/schema/seed changes together with the code that needs them (e.g. a new entity field ships with its Hibernate mapping in the same commit).
