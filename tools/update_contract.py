"""Keep the consolidated application's API contract explicit and reviewable."""
from pathlib import Path
import json
root=Path(__file__).resolve().parents[1];p=root/'postman/specs/crm.openapi.json';s=json.loads(p.read_text())
def param(name,where='query',typ='string',required=False,**extra):return dict(name=name,**{'in':where},required=required,schema=dict(type=typ,**extra))
def operation(id,parameters=None,body=None):
    op={'operationId':id,'parameters':parameters or [],'responses':{'200':{'description':'Success'},'400':{'description':'Invalid request'},'401':{'description':'Bearer token required or revoked'},'403':{'description':'Permission denied'},'409':{'description':'Version conflict'}}}
    if body:op['requestBody']={'required':True,'content':{'application/json':{'schema':body}}}
    return op
paths=s['paths'];paths['/api/dynamic-fields/{resource}']['get']['parameters']=[param('resource','path',required=True)]
paths['/api/lookups/{resource}']={'get':operation('referenceOptions',[param('resource','path',required=True),param('source',required=True)])}
paths['/api/schedule']['get']['parameters']=[param('from',required=True,format='date'),param('to',required=True,format='date')]
fields={n:{'type':'string'} for n in ['name','surname','email','phone','mobile','address','language','theme','currency','dateformat']};fields['version']={'type':'integer'}
paths['/api/profile']['put']=operation('saveProfile',body={'type':'object','required':['version'],'additionalProperties':False,'properties':fields})
paths['/api/profile/password']['post']=operation('changePassword',body={'type':'object','required':['currentPassword','newPassword'],'properties':{'currentPassword':{'type':'string','format':'password'},'newPassword':{'type':'string','format':'password','minLength':10,'maxLength':72}}})
definitions=json.loads((root/'backend/src/main/resources/reports.json').read_text())
for op in paths['/api/reports/{report}'].values():
    for par in op['parameters']:
        if par['name']=='report':par['schema']['enum']=[d['id'] for d in definitions]
        if par['name'] in ['from','to']:par['schema']['format']='date'
    op['responses']['200']['content']={'application/json':{'schema':{'$ref':'#/components/schemas/Report'}},'text/csv':{'schema':{'type':'string'}}}
schemas=s['components'].setdefault('schemas',{})
schemas['Report']={'type':'object','required':['id','title','columns','rows','summary','chart','total','page','size'],'properties':{'id':{'type':'string'},'title':{'type':'string'},'description':{'type':'string'},'columns':{'type':'array','items':{'type':'object','properties':{'key':{'type':'string'},'label':{'type':'string'},'numeric':{'type':'boolean'}}}},'rows':{'type':'array','items':{'type':'object','additionalProperties':True}},'summary':{'type':'object','additionalProperties':{'type':'number'}},'chart':{'type':'array','items':{'type':'object','properties':{'label':{'type':'string'},'value':{'type':'number'}}}},'total':{'type':'integer'},'page':{'type':'integer'},'size':{'type':'integer'}}}
s['servers']=[{'url':'http://localhost:8080'}];p.write_text(json.dumps(s,indent=2))
doc='''# Bond CRM — Spring Boot and Angular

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
'''
for d in definitions:doc+=f"| `{d['legacyAsset']}` | {d['title']} | {d['group']} |\n"
doc+='''
Report dates are inclusive. Blank dates cover the full dataset; Expiring contracts defaults to today through 30 days from today. Contracts use overlapping service periods; interactions use start dates; client growth uses the client-since date. Client and owner filters propagate through related service rows. Monetary conversion uses each record's stored exchange rate. The user-performance page counts interactions and logged effort, and shows assignments separately. Legacy `Place` channel codes are presented as channels rather than pretending they are service-type foreign keys.

## Workspace behavior

- Client/company/contact management, contracts, requests, interactions, notes, assignments, marketing prospects and events, administration, roles and audit history use paged REST record screens.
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
postman collection run "postman/collections/CRM smoke"
```

The live suite verifies one-backend access to all 33 models, all 23 report/query/CSV definitions, client/date/sort/search handling, authentication without session cookies, module and record permissions, typed custom fields, profile concurrency, calendar/tasks, password-token revocation and deactivated accounts. It writes `verification-results.json`. It uses the Docker development database and deactivates its regression fixtures on success.

The OpenAPI contract is `postman/specs/crm.openapi.json`; the generated collection is `postman/collections/Bond CRM`. No Postman cloud publication is performed. `tools/verify_stack.py` is a compatibility entry point for the same single-backend suite.

Original JSF report queries mixed historical `o2CRM*` names, old date columns, hard-coded IDs and two XML files with `.jasper` extensions. Their intended report concepts are implemented as normal PostgreSQL queries and dynamic pages, rather than executing those incompatible assets. Data validity, role policy, chart values and layout should be reviewed with business users before a production cutover. Production deployment still needs its actual hostname/TLS, managed secrets, backups and operational configuration; this task runs the application locally in Docker.
'''
if not (root/'MIGRATION.md').exists():(root/'MIGRATION.md').write_text(doc,encoding='utf-8')
print('Updated API contract and consolidated runtime documentation')
