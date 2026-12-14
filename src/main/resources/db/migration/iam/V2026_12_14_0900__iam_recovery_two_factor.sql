-- Password recovery, two-factor authentication, step-up and own-session revocation
-- (FR-AUTH-005/006/007, SDS 03 §5.1, SDS 06 §2.1–2.3). Additive: PHS-03 rows stay valid.
-- Platform-level like the other iam tables: no org_id and no RLS.

-- TOTP secret encrypted at rest (AES-256-GCM envelope, SDS 06 §6, NFR-SEC-05); key_id names the key-encryption key.
-- Pending until confirmed; recovery codes exist only once confirmed and are stored as keyed hashes.
-- last_used_step stops a TOTP code from being accepted twice.
create table iam.totp_secret (
    user_id             uuid primary key,
    secret_enc          bytea       not null,
    key_id              text        not null,
    confirmed_at        timestamptz,
    recovery_codes_hash text[]      not null default '{}',
    last_used_step      bigint,
    created_at          timestamptz not null,
    constraint fk_totp_secret_user foreign key (user_id) references iam.user_account (id),
    constraint ck_totp_secret_recovery_codes check (confirmed_at is not null or cardinality(recovery_codes_hash) = 0)
);

-- A password sign-in that still needs its second factor (SDS 06 §2.3, the LOGIN_2FA step): 5 minutes, 5 attempts,
-- single use. TOTP and recovery codes are not sent anywhere, so this is not an otp_challenge row.
create table iam.login_challenge (
    id          uuid primary key,
    user_id     uuid        not null,
    expires_at  timestamptz not null,
    attempts    int         not null default 0,
    consumed_at timestamptz,
    ip_hash     text,
    created_at  timestamptz not null,
    constraint fk_login_challenge_user foreign key (user_id) references iam.user_account (id)
);
create index ix_login_challenge_user_open on iam.login_challenge (user_id) where consumed_at is null;

-- Password reset ends every session (BR-SEC-006); a user can end one of their own sessions (FR-AUTH-007).
alter table iam.auth_session drop constraint ck_auth_session_revoke_reason;
alter table iam.auth_session add constraint ck_auth_session_revoke_reason
    check (revoke_reason in ('LOGOUT', 'REFRESH_TOKEN_REUSE', 'PASSWORD_RESET', 'USER_REVOKED'));
-- Listing a user's sessions newest first.
create index ix_auth_session_user_created on iam.auth_session (user_id, created_at desc) where revoked_at is null;

grant select, insert, update, delete on iam.totp_secret to phsms_app;
grant select, insert, update on iam.login_challenge to phsms_app;
grant select, delete on iam.login_challenge to phsms_jobs;

-- J13 identity part: login challenges go a day after they expired, like OTP challenges.
create or replace function iam.purge_expired(p_now timestamptz) returns void language plpgsql as $$
begin
    delete from iam.otp_challenge where expires_at < p_now - interval '1 day';
    delete from iam.refresh_token where expires_at < p_now - interval '1 day';
    delete from iam.login_challenge where expires_at < p_now - interval '1 day';
end $$;
