-- Identity: registration and contact verification (FR-AUTH-001/002, SDS 03 §5.1).
-- Platform-level tables: no org_id and no RLS (one platform identity per person, DEC-01).
create schema iam;

create table iam.user_account (
    id                     uuid primary key,
    status                 text        not null,
    display_name           text        not null,
    locale                 text        not null default 'vi-VN',
    privacy_notice_version text,
    failed_login_count     int         not null default 0,
    locked_until           timestamptz,
    closed_at              timestamptz,
    anonymised_at          timestamptz,
    created_at             timestamptz not null,
    updated_at             timestamptz not null,
    version                int         not null default 0,
    constraint ck_user_account_status check (status in ('PENDING_VERIFICATION', 'ACTIVE', 'LOCKED', 'CLOSED')),
    constraint ck_user_account_locale check (locale in ('vi-VN', 'en-US'))
);

create table iam.user_contact (
    id          uuid primary key,
    user_id     uuid        not null,
    type        text        not null,
    value       citext      not null,
    verified_at timestamptz,
    "primary"   boolean     not null,
    active      boolean     not null default true,
    created_at  timestamptz not null,
    constraint fk_user_contact_user foreign key (user_id) references iam.user_account (id),
    constraint ck_user_contact_type check (type in ('PHONE', 'EMAIL'))
);
-- BR-DAT-012: a verified phone or email belongs to one active identity.
create unique index uq_user_contact_verified on iam.user_contact (type, value)
    where verified_at is not null and active;
create index ix_user_contact_user on iam.user_contact (user_id);

create table iam.credential (
    user_id       uuid primary key,
    password_hash text        not null,
    changed_at    timestamptz not null,
    must_change   boolean     not null default false,
    constraint fk_credential_user foreign key (user_id) references iam.user_account (id)
);

create table iam.otp_challenge (
    id               uuid primary key,
    purpose          text        not null,
    channel          text        not null,
    user_id          uuid,
    contact_id       uuid,
    destination_hash text        not null,
    code_hash        text        not null,
    expires_at       timestamptz not null,
    attempts         int         not null default 0,
    consumed_at      timestamptz,
    ip_hash          text,
    created_at       timestamptz not null,
    constraint fk_otp_challenge_user foreign key (user_id) references iam.user_account (id),
    constraint fk_otp_challenge_contact foreign key (contact_id) references iam.user_contact (id),
    constraint ck_otp_challenge_purpose check (purpose in ('VERIFY_CONTACT', 'LOGIN_2FA', 'PASSWORD_RESET', 'STEP_UP')),
    constraint ck_otp_challenge_channel check (channel in ('SMS', 'EMAIL'))
);
-- Resend cooldown and per-destination / per-IP limits (NFR-SEC-06).
create index ix_otp_challenge_destination on iam.otp_challenge (destination_hash, created_at);
create index ix_otp_challenge_ip on iam.otp_challenge (ip_hash, created_at);

create table iam.consent_record (
    id               uuid primary key,
    user_id          uuid        not null,
    type             text        not null,
    org_id           uuid,
    channel          text,
    document_version text        not null,
    granted_at       timestamptz not null,
    withdrawn_at     timestamptz,
    evidence         jsonb,
    constraint fk_consent_record_user foreign key (user_id) references iam.user_account (id),
    constraint ck_consent_record_type check (type in ('PRIVACY_NOTICE', 'MARKETING', 'PHOTO'))
);

-- Consent records are insert-only; only withdrawn_at may be set afterwards (NFR-PRV-02).
create function iam.consent_record_guard() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        raise exception 'consent_record is insert-only' using errcode = '42501';
    end if;
    if (new.id, new.user_id, new.type, new.org_id, new.channel, new.document_version, new.granted_at, new.evidence)
       is distinct from
       (old.id, old.user_id, old.type, old.org_id, old.channel, old.document_version, old.granted_at, old.evidence)
       or old.withdrawn_at is not null then
        raise exception 'consent_record allows only setting withdrawn_at once' using errcode = '42501';
    end if;
    return new;
end $$;
create trigger trg_consent_record_guard before update or delete on iam.consent_record
    for each row execute function iam.consent_record_guard();

grant usage on schema iam to phsms_app, phsms_jobs;
grant select, insert, update on iam.user_account, iam.user_contact, iam.credential to phsms_app;
grant select, insert, update on iam.otp_challenge to phsms_app;
grant select, insert, update on iam.consent_record to phsms_app;
grant select, delete on iam.otp_challenge to phsms_jobs;
