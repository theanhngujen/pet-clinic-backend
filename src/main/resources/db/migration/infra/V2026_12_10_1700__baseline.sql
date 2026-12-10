-- Baseline shared by all modules (SDS 03 §1, §8; ADR-003).
-- Runs as phsms_owner, which owns the database. Roles are created by the database init script
-- (deploy/postgres/initdb), because Flyway's role has no CREATEROLE.

create extension if not exists pg_trgm with schema public;
create extension if not exists unaccent with schema public;
create extension if not exists btree_gist with schema public;
create extension if not exists citext with schema public;

-- unaccent() is not IMMUTABLE, so generated search columns use this schema-qualified wrapper (NFR-LOC-04).
create or replace function public.f_unaccent_lower(text)
    returns text
    language sql
    immutable
    parallel safe
    strict
as $$
    select lower(public.unaccent('public.unaccent'::regdictionary, $1))
$$;

grant execute on function public.f_unaccent_lower(text) to phsms_app, phsms_jobs, phsms_xread, phsms_report;

-- Technical schema (idempotency, ShedLock, event publication, document sequences arrive with their slices).
grant usage on schema infra to phsms_app, phsms_jobs;
