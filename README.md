# INFO CRM — Spring Boot and Angular

INFO CRM modernizes the legacy BOND CRM into a responsive Angular workspace backed by one stateless Spring Boot application and PostgreSQL. The old service modules were consolidated into one deployable backend; the original `crmbond/` JSF/JPA source is retained as migration reference. This README covers local operation, architecture, CRM modules, permissions, reports, AI, data, and verification.


## Contents

- [Run the CRM](#start-and-sign-in)
- [Architecture and repository map](#application-structure)
- [CRM workspace](#workspace-behavior)
- [Permissions and security](#permissions)
- [Database and demo data](#postgresql-and-meaningful-demo-data)
- [Optional local AI assistant](#optional-local-ai-assistant)
- [Build and verification](#verification)
- [Deployment notes](#deployment-notes)

## At a glance

| Layer | Technology | Local entry point |
| --- | --- | --- |
| Web client | Angular 21, TypeScript, RxJS | `http://localhost:8080` |
| Main API | Spring Boot 3.5, Java 17, JPA, Spring Data | Through the frontend `/api` gateway |
| Database | PostgreSQL 16 | Host `127.0.0.1:15435`; Compose services use `postgres:5432` |
| Optional AI | Spring Boot 3.5, Java 25, Ollama `qwen3:4b` | Authenticated assistant through `:8080`; local agent at `127.0.0.1:8081` |

## Start and sign in

```powershell
Copy-Item .env.example .env
# Set POSTGRES_PASSWORD, CRM_ADMIN_PASSWORD, and CRM_JWT_SECRET in .env first.
docker compose up -d --build --remove-orphans
```

Open **http://localhost:8080**. Username: `admin`. Password: `CRM_ADMIN_PASSWORD` in the local `.env` file. Secrets are ignored by Git. The administrator is initialized only for an empty user table; editing `.env` does not reset an existing password.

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


### Repository map

```text
backend/                 Main Spring Boot CRM API, JPA models, repositories, services and Flyway migrations
frontend/                Angular application, Nginx gateway and UI verification
backend-ai/              Standalone AI Spring Boot project, read-only tools and optional local agent API
compose.yaml             PostgreSQL + CRM backend + Angular frontend
compose.ai.yml           Optional Ollama + backend-ai overlay on the same Compose network
crmbond/                 Original JSF/JPA application kept as migration reference
migration_script.sql     Legacy SQL Server schema script supplied for migration analysis
mssql.txt                Additional supplied database script/reference
postman/                 OpenAPI specification and local API smoke collection
```

The Angular client requests JSON from `/api`. Nginx routes ordinary `/api/**` traffic to `backend`, routes authenticated `/api/assistant/**` traffic to `backend-ai`, and serves the Angular single-page app. PostgreSQL is not exposed beyond host loopback by the default Compose file. Inside Compose, the backend uses `postgres:5432`; `15435` is only the host port.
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
## Optional local AI assistant

`backend-ai` is a standalone Spring Boot service using the exact local Ollama model `qwen3:4b`. It retains authenticated `POST /api/assistant/chat` with per-user CRM permission checks and adds a separate no-credential `POST /api/agent/chat` for loopback/private development use. The agent executes fixed, parameterized Java tools with the dedicated SELECT-only account; structured ad hoc reads are limited to vetted fields that are also checked against the live PostgreSQL catalog. The model cannot submit SQL. Inference runs offline after the Ollama image and model weights are present.

## Start under the existing `bond-crm` Compose project

The base stack must already be running. As a DBA, review and apply [`backend-ai/sql/grants.sql`](backend-ai/sql/grants.sql) to create the dedicated reader role. From the repository root, create `backend-ai/.env.local` with the following values, using the same JWT secret as `.env` and the password granted to the AI reader:

```dotenv
AI_DB_USER=crm_ai_reader
AI_DB_PASSWORD=<the-password-configured-for-the-reader>
CRM_JWT_SECRET=<the-same-secret-as-root-.env>
# Optional:
AI_MODEL_TAG=qwen3:4b
AI_TIME_ZONE=UTC
AI_BIND_ADDRESS=127.0.0.1
```

Then start only the overlay services:

```powershell
docker compose --env-file .env --env-file backend-ai/.env.local -p bond-crm -f compose.yaml -f compose.ai.yml up -d --build ollama backend-ai
```

Ollama persists weights in the Docker volume `bond-crm_ollama-data` and exposes its local API to the host at `127.0.0.1:11434`; `backend-ai` reaches it over the Compose network as `http://ollama:11434`. The agent API defaults to the host loopback at `127.0.0.1:8081`. Keep `AI_BIND_ADDRESS=127.0.0.1` for local use. Changing it to a private host interface allows unauthenticated access from that network; use only a trusted, firewalled network. Do not publish this route to the public internet. The model is not bundled in either image. Pull and confirm it with:

```powershell
docker compose --env-file .env --env-file backend-ai/.env.local -p bond-crm -f compose.yaml -f compose.ai.yml exec ollama ollama ls
docker compose --env-file .env --env-file backend-ai/.env.local -p bond-crm -f compose.yaml -f compose.ai.yml exec ollama ollama pull qwen3:4b
docker compose --env-file .env --env-file backend-ai/.env.local -p bond-crm -f compose.yaml -f compose.ai.yml exec backend-ai wget -qO- http://localhost:8081/actuator/health/readiness
```

The overlay defaults to CPU inference, one concurrent generation, an 8 GiB Ollama container limit, and a 3 GiB Spring service limit. Set `OLLAMA_MEMORY_LIMIT`, `OLLAMA_CPUS`, `AI_MEMORY_LIMIT`, and `AI_CPUS` in `backend-ai/.env.local` to fit the Docker Desktop allocation. Keep enough Docker VM memory available for the model. Java is Temurin JDK/JRE 25; the Spring container itself has a 1 GiB heap.

## Database, rules and authentication

Review and apply [`backend-ai/sql/grants.sql`](backend-ai/sql/grants.sql) as a PostgreSQL DBA using the application database's owner account. It creates the dedicated `crm_ai_reader` role and grants SELECT on the full `public` application schema plus the approved `ai_read` views, with no write privileges. Supply that role's password as `AI_DB_PASSWORD`. `ReadOnlyDatabase` checks the effective grants at readiness. Backend configuration disables Hibernate schema generation, SQL initialization, Flyway, and Liquibase; its DB session is read-only and the role has a 3 second `statement_timeout`.

The verified business-rule catalog is `src/main/resources/crm-business-rules.json`. It is based on `DashboardController`, `ReportController`, report definitions, the backend application catalog, UI status enums and entity mappings. It defines active prospects as distinct active `potentialclients.id` rows, interaction logs by `interactionlogs.createddate`, active contracts by status 0 and overlapping contract dates, and location through city/state/address. It records that NID is absent and NIPT is a separate Tax ID. Configure `AI_TIME_ZONE` (default UTC) to interpret inclusive date ranges; PostgreSQL timestamps are stored without time zones. Unresolved terms are reported as clarification requests.

`POST /api/assistant/chat` continues to require a valid CRM bearer token and enforces that user's tenant, module and record permissions. `POST /api/agent/chat` intentionally has no authentication and uses the global approved read catalog, so the service publishes it only to loopback by default. Do not route this unauthenticated endpoint through the Angular gateway. Change `AI_BIND_ADDRESS` only for an explicitly intended private network.

## Request example

Use a current CRM bearer token:

```http
POST http://localhost:8080/api/assistant/chat
Authorization: Bearer <crm-access-token>
Content-Type: application/json

{"question":"What happened with client 12 in the last 30 days?","clientId":12}
```

The response includes `answer`, `conversationId`, `references` with CRM record IDs/dates, and tool evidence. The Angular application should continue using the authenticated `/api/assistant/**` route through the existing frontend gateway.

The separate local agent request needs no Authorization header:

```http
POST http://127.0.0.1:8081/api/agent/chat
Content-Type: application/json

{"question":"How many potential clients were created this month?"}
```

Its response includes `answer`, `conversationId`, `source`, `appliedFilters`, `dateRange`, `truncated`, and the tool evidence. Each request gets an isolated one-turn context; the stateless endpoint does not retain anonymous conversation history.

## Verification

`python backend-ai/tools/verify.py` creates an isolated PostgreSQL test database and runs the Spring tests. Those tests use a **test double** for generation while exercising real HTTP/JWT/permissions/read-only grants. The live Qwen smoke check is separate. The rule catalog and field mappings document source files and unresolved NID semantics.

### Configuration lookup cache

After login the frontend fetches the authenticated, permission-filtered `/api/lookups` bundle for infrequently changed configuration entities: aims, claims, interaction categories and service types, priorities, states, currencies, users, roles, cities, business types, contract types, event categories and potential-contact categories. Foreign-key cells in CRM and report tables resolve against those cached `{id, label}` choices. Primary record IDs are hidden from list tables. Lookups refresh after five minutes and entity edits invalidate their cache. Record lists such as requests and interaction/work logs use short-lived page caches because those records change frequently; writes clear the corresponding cache. The backend applies the caller's resource and record permissions before returning choices.

### Deployment notes

The Compose files are for local development and demonstration. Before a production deployment, provide TLS and a public hostname at a reverse proxy, managed secrets, database backups and tested restore procedures, monitoring, resource sizing, and a reviewed data migration. Keep PostgreSQL and the unauthenticated `/api/agent/chat` route off public interfaces. Use the optional AI overlay only where local inference is intended and its model has been provisioned. Neither the migration scripts nor this repository's sample seed data should be treated as a production customer export.

For the detailed migration findings and legacy report mapping, see [MIGRATION.md](MIGRATION.md). For AI setup details in isolation, see [backend-ai/README.md](backend-ai/README.md).
