# Demo workspaces

Open http://localhost:8080 and use these accounts:

| Username | Access | Password in local `.env` |
| --- | --- | --- |
| `service.demo` | Companies, clients, claims, contracts, service interactions, notes, requests and assignments | `CRM_SERVICE_DEMO_PASSWORD` |
| `marketing.demo` | Prospects, marketing contacts, contact events, categories and references | `CRM_MARKETING_DEMO_PASSWORD` |
| `administrator.demo` | All modules, account/permission management, configuration, audit and reports | `CRM_ADMINISTRATOR_DEMO_PASSWORD` |

The existing `admin` account retains its current password. Run `python tools/seed_personas.py` after startup to create these demo accounts and linked work. Passwords are generated once; rerunning does not reset existing credentials. These are local demo users, not production staff accounts.

Each dashboard is built from the caller's permitted records. Activity windows cover 30, 90 or 365 days. Snapshot KPIs show active records; time-based cards compare with the preceding window. Contract amounts stay separated by currency. Customize lets each user hide or restore panels in their own browser.
