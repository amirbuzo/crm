# Bond CRM — Spring Boot and Angular

The running CRM consists of **one stateless Spring Boot application**, Angular and PostgreSQL. The six service modules have been consolidated and removed. The original `crmbond` source and its pre-existing changes are preserved as the migration reference.

## Start and sign in

```powershell
docker compose up -d --build --remove-orphans
```

Open **http://localhost:8080**. Username: `admin`. Password: `CRM_ADMIN_PASSWORD` in the local `.env` file. For a new checkout copy `.env.example` to `.env` and replace every placeholder. Secrets are ignored by Git. The administrator is initialized only for an empty user table; editing `.env` does not reset an existing password.

There are three containers: `backend`, `frontend`, and `postgres`. Only the Angular gateway (`127.0.0.1:8080`) and PostgreSQL (`127.0.0.1:15435`, database `crm`) publish host ports. The existing `bond-crm_crm-data` volume is retained. `docker compose down` stops the stack without erasing the database.

## Application structure

`backend/pom.xml` builds one executable JAR. `backend/src/main` contains JPA entities, Spring Data repositories, REST controllers, transactional business services and Flyway migrations. Domain names in the catalog organize navigation; they are not independently deployed services. Angular calls a single canonical `/api` namespace. Nginx serves the Angular build and forwards `/api` to the backend.

The backend creates no HTTP sessions. Every request authenticates a signed, expiring bearer JWT. Tokens stay in Angular memory; reloading requires sign-in. There are no sticky sessions or in-process authentication state. Database-backed role checks apply changes immediately, and disabled accounts are rejected on every request. Password changes increment `tokenversion` and invalidate previous tokens. Passwords use BCrypt and hashes are never returned by record APIs.

## Dynamic reports replacing Jasper

All **23** legacy Jasper assets now have a dynamic Angular report definition and a backend query. No Jasper runtime or serialized report loader is required. The original assets remain untouched for reference. The backend does not accept SQL from the browser.

Open **Reports** to browse report cards, then choose a page. Reports have date, client, owner, search and optional record-ID filters; sortable paginated tables; summary metrics; and charts where an aggregate makes sense. CSV uses the same filters and sorting as the page. Print/PDF prints the currently displayed report page; it does not recreate the old Jasper typography or proprietary Excel/RTF layout. CSV exports are limited to 20,000 matching rows and ask the caller to narrow filters above that limit.

| Original asset | Dynamic page | Group |
| --- | --- | --- |
| `client_analysis.jasper` | Client growth | Clients |
| `client_contract.jasper` | Contract coverage | Clients |
| `client_interaction.jasper` | Client service activity | Clients |
| `client_priority.jasper` | Client priorities | Clients |
| `client_relation.jasper` | Relationship overview | Clients |
| `client_status.jasper` | Client legal status | Clients |
| `client_type.jasper` | Business sectors | Clients |
| `contract.jasper` | Contract details | Contracts |
| `contract_preview.jasper` | Latest contract | Contracts |
| `contract_report.jasper` | Contract register | Contracts |
| `finishing_contracts.jasper` | Expiring contracts | Contracts |
| `history.jasper` | Service history | Service |
| `interaction.jasper` | Service register | Service |
| `InteractionService.jasper` | Interaction details | Service |
| `logs.jasper` | Interaction notes | Service |
| `request.jasper` | Customer requests | Service |
| `service_aim.jasper` | Service objectives | Service |
| `service_analysis.jasper` | Service growth | Service |
| `service_contract.jasper` | Contracted service | Service |
| `service_priority.jasper` | Service priorities | Service |
| `service_type.jasper` | Service channels | Service |
| `uncontactedclient_report.jasper` | Clients needing follow-up | Clients |
| `user_performance.jasper` | Team activity | Team |

Report dates are inclusive. Blank dates cover the full dataset; Expiring contracts defaults to today through 30 days from today. Contracts use overlapping service periods; interactions use start dates; client growth uses the client-since date. Client and owner filters propagate through related service rows. Monetary conversion uses each record's stored exchange rate. The user-performance page counts interactions and logged effort, and shows assignments separately. Legacy `Place` channel codes are presented as channels rather than pretending they are service-type foreign keys.

## Workspace behavior

### INFO CRM overview

The Angular app is branded **INFO CRM**, including its browser title and sign-in page. The enterprise shell groups navigation into Workspace (including marketing), Clients, Contracts, Services and Administration. All catalog modules remain reachable; interaction logs share the interaction workspace. Existing Docker project, database volume, token issuer and Java package names are retained so rebranding does not disconnect the existing data.

Overview starts with Active clients, Live contracts, Open requests and Open services, where permitted. Marketing-only users receive their permitted marketing KPIs. Customize adds other KPIs and secondary insight panels and saves choices per username in browser storage. The activity window, client and owner share one filter row; Reset restores 90 days and clears client/owner filters. Current portfolio totals retain their snapshot semantics. Activity metrics retain the selected time window.

Recent open requests are ordered by created date and ID descending, limited to six. Overdue follow-ups come from the existing permission-filtered agenda (up to eight due or planned events); the UI labels the displayed subset and links directly to each record. Service-only users see upcoming service work instead of marketing data. Request status is a current distribution, not an invented time series. New record lists the server-provided, write-permitted creation actions. Record editors, New record and Customize use native dialogs with focus containment, Escape and an inert background.

Angular remains on **21.2.27** (CLI/build **21.2.33**). No UI component library was previously installed. `signal` and `computed` now manage filters, results and derived KPI/panel choices with `OnPush`; request sequence guards prevent late responses replacing newer results. Secondary standalone `DashboardPanels` uses `@defer (on viewport)`, producing a separate lazy JavaScript chunk. Its data still comes from the existing dashboard response; deferred rendering does not claim to reduce backend query work.

Technology decisions checked against the official documentation on 15 December 2026:

- Angular 21 is in LTS through June 2027; no major upgrade is required for this redesign. [Release policy](https://angular.dev/reference/releases).
- Signals/computed fit the small local state and derived values. Existing HttpClient and template-driven forms are retained. [Signals](https://angular.dev/guide/signals).
- Signal Forms are experimental in Angular 21; the current comparison lists stability from v22. Existing simple forms do not justify a migration to an experimental API. [Form comparison](https://angular.dev/guide/forms/signals/comparison).
- Angular Aria/CDK can support future complex comboboxes or menus. Here, native selects and dialogs provide the needed behavior without introducing another runtime UI library. [Angular Aria](https://angular.dev/guide/aria/overview).
- Deferrable views solve secondary-panel code loading; they are not applied to the primary KPIs or attention queues. [Deferred views](https://angular.dev/guide/templates/defer).

Run `npm.cmd --prefix frontend run test:overview` against the running Docker stack and installed Chrome. The Playwright suite reads ignored `.env` credentials and checks normal UI entry points, role-specific actions, dialogs, filter/reset/refresh behavior and 1440/1024/390px layouts. Ordinary cases use live data; the error/empty-state case explicitly simulates API responses. Tracing is disabled to avoid recording credentials. Screenshots and JSON results go to ignored `frontend/test-results/`.

The role-aware dashboard provides snapshot KPIs, 30/90/365-day activity trends and comparisons, request status and queues, upcoming work, renewals, contract amounts by currency, marketing stages and follow-ups, staff workload, configuration links and recent changes. Each query honors the caller's module permissions and record allowlists. New record opens permitted creation forms. Customize saves KPI and panel selections separately for each username; no tokens or dashboard data are stored there.

The navy/indigo interface includes icons, the current local date, interactive donut/bar views with numeric legends, and client/owner filters. Filters apply on the backend to related records; unavailable filters are rejected. The account avatar opens a keyboard-accessible menu for profile, staff directory, calendar, tasks, administration (administrators only), and sign-out. The staff directory exposes enabled staff names and roles without personal contact details or credentials.

**Interactions & logs** is one service workspace: filter the queue by customer, priority, status, search or dates; select an interaction to see its customer, schedule, assigned staff, planned/logged hours, status and chronological notes. Add a work note with time, activity type and outcome directly beside the interaction. Status updates require its current version. New notes use the authenticated author and selected interaction/contact; existing notes retain their author and cannot move to another parent. Module and individual record grants apply to both parent and notes, including note counts and hours. The service editor remains available from the same page.

Three local demo workspaces are available: `service.demo` (`CRM_SERVICE`), `marketing.demo` (`MARKETING`) and `administrator.demo` (`ADMIN`). Their generated passwords are in the ignored `.env` file; see `DEMO_USERS.md`. Run `python tools/seed_personas.py` to create the accounts and their linked activity. It preserves existing passwords. `CRM_SERVICE` grants company/client/contract/claim/service operations without user/permission administration or marketing access.

Run `python tools/verify_dashboard.py` to check all three role boundaries, KPI calculations, time windows, assigned work, and dashboard record restrictions. Results are written to `dashboard-verification.json`.

- Client/company/contact management, contracts, requests, assignments, marketing prospects and events, administration, roles and audit history use paged REST record screens. Interactions and notes share the connected service workspace.
- Edits require the current JPA version. Stale changes return 409. Deactivation preserves history; inactive records can be edited and reactivated. Server-side audit fields and timestamps are not writable by clients.
- Calendar shows assigned service work and marketing contact events in a month grid. My tasks lists the signed-in user's assignments. Opening a task or event opens its underlying record.
- Profile supports personal details and preferences. English/Albanian navigation and common record labels, preferred currency, theme and date-format preferences are saved per user. Report definitions and some specialist labels remain English.
- Password changes require the existing password and matching confirmation in Angular; old tokens are revoked.
- Dynamic fields have typed text/number/date/boolean/choice widgets, required and length checks, configured regex validation, and persistent JSON attributes. Reference selectors return only allowed ID/label pairs.

## Permissions

Module roles retain the old navigation roles. ADMIN can administer all resources. Active `userpermission` rows override read/write access by matching the referenced `userrights.name` to a resource name, a navigation domain or `*`; a matching false flag denies that action. Administrator access bypasses these restrictions.

`userentitypermission.resource` is the explicit modern resource name, such as `requests`. When a non-admin user has active rows for that resource, those rows form a record allowlist. `readright` and `writeright` apply to individual records; lists and direct ID access enforce them. The old integer `entitytype` is retained for data compatibility, but the supplied legacy code did not define its numeric mapping, so it is not guessed. Existing imported grants need a verified `resource` mapping.

## PostgreSQL and meaningful demo data

Flyway V1 translates the supplied DDL and supplements fields/tables evidenced by the Java mappings. V2 installs reference data: currencies, geography, priorities, sectors, contract types, service aims/claims/channels and marketing categories. V3 adds stateless-token versioning and explicit record permission fields. SQL Server's internal `sysdiagrams` is excluded. No jTDS or SQL Server driver is used by the new app.

```powershell
python tools/enrich_demo.py
```

This explicitly seeds fictional companies labeled **Demo**, using `.example` addresses: Adriatic Digital, Balkan Office Supply, Danube Consulting and Shkodra Retail. The dataset includes linked contacts and contracts, pending requests, twelve historical reviews with work notes, assigned account reviews, a prospect with discovery/follow-up activity and a typed Support tier field. One new client intentionally has no contract or service history so coverage and follow-up reports demonstrate both cases. Running the seed again does not duplicate records. Demo customer creation is manual; production reference migrations do not invent real customers.

The supplied `mssql.txt` and `migration_script.sql` contain schema definitions, not a customer export. No production customer data has been imported. An actual data export is required for that migration. Timestamps retain the original local-time semantics.

## Verification

```powershell
mvn -f backend/pom.xml clean package
npm.cmd --prefix frontend ci
npm.cmd --prefix frontend run build
python tools/verify_app.py
python tools/verify_dashboard.py
python tools/verify_experience.py
postman collection run "postman/collections/CRM smoke"
```

The live suite verifies one-backend access to all 33 models, all 23 report/query/CSV definitions, client/date/sort/search handling, authentication without session cookies, module and record permissions, typed custom fields, profile concurrency, calendar/tasks, password-token revocation and deactivated accounts. It writes `verification-results.json`. It uses the Docker development database and deactivates its regression fixtures on success.

The OpenAPI contract is `postman/specs/crm.openapi.json`; the generated collection is `postman/collections/Bond CRM`. No Postman cloud publication is performed. `tools/verify_stack.py` is a compatibility entry point for the same single-backend suite.

`experience-verification.json` records live staff privacy, dashboard filters, interaction queue filtering, note creation/validation, status concurrency, author preservation, and parent/note permission checks. Its fixtures are deactivated in a finally block, including on failure. The Postman smoke collection also checks that the staff and interaction APIs reject anonymous access.

Original JSF report queries mixed historical `o2CRM*` names, old date columns, hard-coded IDs and two XML files with `.jasper` extensions. Their intended report concepts are implemented as normal PostgreSQL queries and dynamic pages, rather than executing those incompatible assets. Data validity, role policy, chart values and layout should be reviewed with business users before a production cutover. Production deployment still needs its actual hostname/TLS, managed secrets, backups and operational configuration; this task runs the application locally in Docker.
