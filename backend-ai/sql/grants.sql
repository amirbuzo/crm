-- DBA-reviewed installation. Run as the CRM database owner, NOT as backend-ai.
-- Supply AI_DB_PASSWORD through the DBA session environment, or set ai_password in psql.
-- No application startup migration executes this script.
\if :{?ai_password}
\else
  \getenv ai_password AI_DB_PASSWORD
\endif
\if :{?ai_password}
\else
  -- An error with ON_ERROR_STOP gives batch callers a nonzero exit status.
  DO $$ BEGIN RAISE EXCEPTION 'Supply the dedicated reader password'; END $$;
\endif
BEGIN;
SELECT 'CREATE ROLE crm_ai_readonly NOLOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION' WHERE NOT EXISTS(SELECT 1 FROM pg_roles WHERE rolname='crm_ai_readonly') \gexec
SELECT format('CREATE ROLE crm_ai_reader LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION PASSWORD %L', :'ai_password') WHERE NOT EXISTS(SELECT 1 FROM pg_roles WHERE rolname='crm_ai_reader') \gexec
ALTER ROLE crm_ai_reader NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION;
GRANT crm_ai_readonly TO crm_ai_reader;
ALTER ROLE crm_ai_reader SET default_transaction_read_only=on;
ALTER ROLE crm_ai_reader SET statement_timeout='3s';
ALTER ROLE crm_ai_reader SET lock_timeout='1s';
ALTER ROLE crm_ai_reader SET search_path=ai_read,pg_catalog;
SELECT format('GRANT CONNECT ON DATABASE %I TO crm_ai_readonly',current_database()) \gexec
CREATE SCHEMA IF NOT EXISTS ai_read;
REVOKE ALL ON SCHEMA ai_read FROM PUBLIC;
GRANT USAGE ON SCHEMA ai_read TO crm_ai_readonly;
CREATE OR REPLACE VIEW ai_read.identity_users WITH(security_barrier=true) AS SELECT id,isactive,tokenversion FROM public.users;
CREATE OR REPLACE VIEW ai_read.roles WITH(security_barrier=true) AS SELECT id,name,isactive FROM public.roles;
CREATE OR REPLACE VIEW ai_read.user_roles WITH(security_barrier=true) AS SELECT userid,role FROM public.user_roles;
CREATE OR REPLACE VIEW ai_read.permissions WITH(security_barrier=true) AS SELECT p.id,p.userrefid,p.readright,p.isactive,r.name AS rightname,r.isactive AS rightactive FROM public.userpermission p JOIN public.userrights r ON r.id=p.rightrefid;
CREATE OR REPLACE VIEW ai_read.record_permissions WITH(security_barrier=true) AS SELECT id,userrefid,resource,entityid,readright,isactive FROM public.userentitypermission;
CREATE OR REPLACE VIEW ai_read.clients WITH(security_barrier=true) AS SELECT id,clientname,isactive,legalstatus,bussinesstype,priority,clientsincedate,address,city,useridassistent FROM public.clients;
CREATE OR REPLACE VIEW ai_read.potentialclients WITH(security_barrier=true) AS SELECT id,name,status,createddate,address,priority,isactive FROM public.potentialclients;
CREATE OR REPLACE VIEW ai_read.contactclients WITH(security_barrier=true) AS SELECT id,clientid,isactive,name,surname,position,departament,email,officeaddress,officenumber,mobilephone,createddate FROM public.contactclients;
CREATE OR REPLACE VIEW ai_read.contracts WITH(security_barrier=true) AS SELECT id,clientid,datestarted,datefinished,status,contractvalue,currency,isactive,type,contractdate,information FROM public.contracts;
CREATE OR REPLACE VIEW ai_read.interactionservices WITH(security_barrier=true) AS SELECT id,clientcontactid,userdescription,datestarted,datefinished,status,isactive,usermodified,priority,place,aimid,categoryid,period,price,othercost,currency,contract FROM public.interactionservices;
CREATE OR REPLACE VIEW ai_read.interactionlogs WITH(security_barrier=true) AS SELECT id,interactionid,note,createddate,timeperiod,isactive,userid,interactionstatus,interactiontype FROM public.interactionlogs;
CREATE OR REPLACE VIEW ai_read.requests WITH(security_barrier=true) AS SELECT id,clientcontactid,description,createddate,status,isactive,userid,claimid,priority FROM public.requests;
CREATE OR REPLACE VIEW ai_read.assigns WITH(security_barrier=true) AS SELECT id,interactionid,userid,createddate,isactive FROM public.assigns;
CREATE OR REPLACE VIEW ai_read.bussinesstypes WITH(security_barrier=true) AS SELECT id,bussinesstype,isactive FROM public.bussinesstypes;
CREATE OR REPLACE VIEW ai_read.contracttypes WITH(security_barrier=true) AS SELECT id,description,isactive FROM public.contracttypes;
CREATE OR REPLACE VIEW ai_read.priorities WITH(security_barrier=true) AS SELECT id,priorityname,isactive FROM public.priorities;
CREATE OR REPLACE VIEW ai_read.aims WITH(security_barrier=true) AS SELECT id,aimdescription,isactive FROM public.aims;
CREATE OR REPLACE VIEW ai_read.interactioncategories WITH(security_barrier=true) AS SELECT id,description,isactive FROM public.interactioncategories;
CREATE OR REPLACE VIEW ai_read.claims WITH(security_barrier=true) AS SELECT id,claimdescription,isactive FROM public.claims;
CREATE OR REPLACE VIEW ai_read.cities WITH(security_barrier=true) AS SELECT id,description,stateid,isactive FROM public.cities;
CREATE OR REPLACE VIEW ai_read.states WITH(security_barrier=true) AS SELECT id,description,isactive FROM public.states;
CREATE OR REPLACE VIEW ai_read.users WITH(security_barrier=true) AS SELECT id,name,surname,username,isactive FROM public.users;
CREATE OR REPLACE VIEW ai_read.currency WITH(security_barrier=true) AS SELECT id,code FROM public.currency WHERE isactive=true;
GRANT SELECT ON ai_read.identity_users,ai_read.roles,ai_read.user_roles,ai_read.permissions,ai_read.record_permissions,
  ai_read.clients,ai_read.potentialclients,ai_read.contactclients,ai_read.contracts,ai_read.interactionservices,ai_read.interactionlogs,ai_read.requests,ai_read.assigns,
  ai_read.bussinesstypes,ai_read.contracttypes,ai_read.priorities,ai_read.aims,ai_read.interactioncategories,ai_read.claims,
  ai_read.cities,ai_read.states,ai_read.users,ai_read.currency TO crm_ai_readonly;
-- The agent needs read access to the current application schema. AgentReadTools still restricts
-- identifiers to its vetted business catalog and never offers password or secret fields as tools.
GRANT USAGE ON SCHEMA public TO crm_ai_readonly;
GRANT SELECT ON ALL TABLES IN SCHEMA public TO crm_ai_readonly;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT ON TABLES TO crm_ai_readonly;
COMMIT;
