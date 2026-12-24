-- Auth: who is signed in where, and the refresh tokens that keep them signed in (ADR 0006).
create schema auth;

create table auth.sign_in (
    id         uuid        primary key,
    -- The web app of staff or the mobile app of Customers.
    app        varchar(10) not null,
    -- A staff member or a Customer Account, records of other modules referenced by id only (no cross-schema foreign
    -- keys).
    person_id  uuid        not null,
    started_at timestamptz not null,
    -- Set once: none of its refresh tokens works from then on.
    revoked_at timestamptz,
    constraint sign_in_app_check check (app in ('WEB', 'MOBILE'))
);

-- All Sign-Ins of a person are revoked together.
create index sign_in_person_id_idx on auth.sign_in (person_id);

create table auth.refresh_token (
    id            uuid         primary key,
    sign_in_id    uuid         not null references auth.sign_in (id),
    -- Keyed with the pepper from configuration: the token itself is stored nowhere.
    token_hash    varchar(100) not null constraint refresh_token_token_hash_key unique,
    expires_at    timestamptz  not null,
    -- A spent token stays, so using it again is noticed.
    first_used_at timestamptz
);

grant usage on schema auth to phsms_app;
grant select, insert, update on auth.sign_in, auth.refresh_token to phsms_app;
