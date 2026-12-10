-- Sessions and rotating refresh tokens (FR-AUTH-003/007, SDS 03 §5.1, SDS 06 §2.2).
-- Platform-level like the other iam tables: no org_id and no RLS; org_id is the active context only.
create table iam.auth_session (
    id                  uuid primary key,
    user_id             uuid        not null,
    context_type        text        not null,
    org_id              uuid,
    employee_id         uuid,
    branch_scope        uuid[],
    amr                 text[]      not null,
    step_up_at          timestamptz,
    idle_expires_at     timestamptz not null,
    absolute_expires_at timestamptz not null,
    revoked_at          timestamptz,
    revoke_reason       text,
    user_agent          text,
    ip_hash             text,
    created_at          timestamptz not null,
    constraint fk_auth_session_user foreign key (user_id) references iam.user_account (id),
    constraint ck_auth_session_context check (context_type in ('OWNER', 'STAFF', 'PLATFORM')),
    constraint ck_auth_session_revoke_reason check (revoke_reason in ('LOGOUT', 'REFRESH_TOKEN_REUSE'))
);
create index ix_auth_session_user_active on iam.auth_session (user_id) where revoked_at is null;

-- Only the SHA-256 of a refresh token is stored. One family per session; reuse of a used token revokes it.
create table iam.refresh_token (
    id         uuid primary key,
    session_id uuid        not null,
    family_id  uuid        not null,
    token_hash text        not null,
    issued_at  timestamptz not null,
    used_at    timestamptz,
    expires_at timestamptz not null,
    constraint fk_refresh_token_session foreign key (session_id) references iam.auth_session (id),
    constraint uq_refresh_token_hash unique (token_hash)
);
create index ix_refresh_token_session on iam.refresh_token (session_id);

grant select, insert, update on iam.auth_session, iam.refresh_token to phsms_app;
grant select, delete on iam.refresh_token to phsms_jobs;

-- J13 also drops refresh tokens a day after they expired (SDS 08 J13); sessions stay for the audit trail.
create or replace function infra.run_technical_purge(p_now timestamptz) returns void language plpgsql as $$
begin
    -- OTP challenges > 1 day (SDS 08 J13).
    delete from iam.otp_challenge where expires_at < p_now - interval '1 day';
    delete from iam.refresh_token where expires_at < p_now - interval '1 day';
    perform audit.ensure_partitions(3);
end $$;
