# INFO CRM AI assistant

`backend-ai` is a standalone Spring Boot service using the exact local Ollama model `qwen3.5:9b`. It retains authenticated `POST /api/assistant/chat` with per-user CRM permission checks and adds a separate no-credential `POST /api/agent/chat` for loopback/private development use. The agent executes fixed, parameterized Java tools with the dedicated SELECT-only account; structured ad hoc reads are limited to vetted fields that are also checked against the live PostgreSQL catalog. The model cannot submit SQL. Inference runs offline after the Ollama image and model weights are present.

## Start under the existing `bond-crm` Compose project

The base stack must already be running. From the repository root, set `backend-ai/.env.local` with the dedicated reader credentials and the same `CRM_JWT_SECRET` as the CRM's `.env`. Then start only the overlay services:

```powershell
docker compose --env-file .env --env-file backend-ai/.env.local -p bond-crm -f compose.yaml -f compose.ai.yml up -d --build ollama backend-ai
```

Ollama persists weights in the Docker volume `bond-crm_ollama-data` and exposes its local API to the host at `127.0.0.1:11434`; `backend-ai` reaches it over the Compose network as `http://ollama:11434`. The agent API defaults to the host loopback at `127.0.0.1:8081`. Keep `AI_BIND_ADDRESS=127.0.0.1` for local use. Changing it to a private host interface allows unauthenticated access from that network; use only a trusted, firewalled network. Do not publish this route to the public internet. The model is not bundled in either image. Pull and confirm it with:

```powershell
docker compose --env-file .env --env-file backend-ai/.env.local -p bond-crm -f compose.yaml -f compose.ai.yml exec ollama ollama ls
docker compose --env-file .env --env-file backend-ai/.env.local -p bond-crm -f compose.yaml -f compose.ai.yml exec ollama ollama pull qwen3.5:9b
docker compose --env-file .env --env-file backend-ai/.env.local -p bond-crm -f compose.yaml -f compose.ai.yml exec backend-ai wget -qO- http://localhost:8081/actuator/health/readiness
```

The overlay defaults to CPU inference, one concurrent generation, an 8 GiB Ollama container limit, and a 3 GiB Spring service limit. Set `OLLAMA_MEMORY_LIMIT`, `OLLAMA_CPUS`, `AI_MEMORY_LIMIT`, and `AI_CPUS` in `backend-ai/.env.local` to fit the Docker Desktop allocation. Keep enough Docker VM memory available for the model. Java is Temurin JDK/JRE 25; the Spring container itself has a 1 GiB heap.

## Database, rules and authentication

Review and apply `sql/grants.sql` as a PostgreSQL DBA using the application database's owner account. It creates the dedicated `crm_ai_reader` role and grants SELECT on the full `public` application schema plus the approved `ai_read` views, with no write privileges. Supply that role's password as `AI_DB_PASSWORD`. `ReadOnlyDatabase` checks the effective grants at readiness. Backend configuration disables Hibernate schema generation, SQL initialization, Flyway, and Liquibase; its DB session is read-only and the role has a 3 second `statement_timeout`.

The verified business-rule catalog is `src/main/resources/crm-business-rules.json`. It is based on `DashboardController`, `ReportController`, report definitions, the backend application catalog, UI status enums and entity mappings. It defines active prospects as distinct active `potentialclients.id` rows, interaction logs by `interactionlogs.createddate`, active contracts by status 0 and overlapping contract dates, and location through city/state/address. It records that NID is absent and NIPT is a separate Tax ID. Configure `AI_TIME_ZONE` (default UTC) to interpret inclusive date ranges; PostgreSQL timestamps are stored without time zones. Unresolved terms are reported as clarification requests.

`POST /api/assistant/chat` continues to require a valid CRM bearer token and enforces that user's tenant, module and record permissions. `POST /api/agent/chat` intentionally has no authentication and uses the global approved read catalog, so the service publishes it only to loopback by default. Do not route this unauthenticated endpoint through the Angular gateway. Change `AI_BIND_ADDRESS` only for an explicitly intended private network.

The authenticated Angular chat now retrieves live, typed records for accessible clients (including counts by business type), prospects and their verified stages, contracts and contract types, client contacts, interactions, interaction logs, requests, and tasks assigned to the signed-in user. Counts are calculated by PostgreSQL before list pagination. Interaction-log counts use `interactionlogs.createddate`; interaction services and their log rows are treated as separate entities. Multi-entity questions trigger reads for each named entity. Pages default to five displayed records, with the exact total and truncation metadata in evidence. The assistant uses Qwen to explain current results; it is not fine-tuned on a copied database dump, so changes to CRM data are visible on the next question.

The model is never given SQL access. Each read uses fixed, parameterized queries through `ai_read` views, with the current tenant and CRM access rules checked for each authenticated request and tool call. The database reader remains SELECT-only. UTF-8 source encoding is set in `frontend/.editorconfig`; Albanian translations and assistant quick-start prompts are stored as Unicode UTF-8 text.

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
