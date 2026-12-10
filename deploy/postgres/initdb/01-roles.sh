#!/bin/bash
# Creates the PHSMS database roles (SDS 03 §2). Runs once, as the PostgreSQL superuser, when the
# data directory is initialised (docker-entrypoint-initdb.d). Passwords come from the environment.
set -euo pipefail

: "${PHSMS_DB_OWNER_PASSWORD:?}" "${PHSMS_DB_APP_PASSWORD:?}" "${PHSMS_DB_JOBS_PASSWORD:?}" "${PHSMS_DB_XREAD_PASSWORD:?}"

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
  -v owner_pw="$PHSMS_DB_OWNER_PASSWORD" \
  -v app_pw="$PHSMS_DB_APP_PASSWORD" \
  -v jobs_pw="$PHSMS_DB_JOBS_PASSWORD" \
  -v xread_pw="$PHSMS_DB_XREAD_PASSWORD" <<'SQL'
-- DDL owner: Flyway only.
create role phsms_owner login password :'owner_pw' nosuperuser nocreaterole nocreatedb nobypassrls;
-- Application, scheduler and cross-tenant read pools. Row-level security always applies.
create role phsms_app   login password :'app_pw'   nosuperuser nocreaterole nocreatedb nobypassrls;
create role phsms_jobs  login password :'jobs_pw'  nosuperuser nocreaterole nocreatedb nobypassrls;
create role phsms_xread login password :'xread_pw' nosuperuser nocreaterole nocreatedb nobypassrls;
-- Reporting role: no login; used through SET LOCAL ROLE from the app pool, so not inherited.
create role phsms_report nologin nosuperuser nocreaterole nocreatedb nobypassrls;
grant phsms_report to phsms_app with inherit false, set true;

-- The owner role owns the database (and therefore the public schema) so that Flyway can
-- create schemas and trusted extensions.
select format('alter database %I owner to phsms_owner', current_database()) \gexec
revoke all on database :"DBNAME" from public;
grant connect, temporary on database :"DBNAME" to phsms_app, phsms_jobs, phsms_xread;
SQL
