-- Staff: Admins (no Clinic), Veterinarians and Customer Service Staff (exactly one Clinic).
create schema staff;

create table staff.staff_member (
    id            uuid         primary key,
    version       bigint       not null,
    username      varchar(64)  not null unique,
    -- Peppered BCrypt hash; the password itself is never stored.
    password_hash varchar(100) not null,
    role          varchar(32)  not null check (role in ('ADMIN', 'VETERINARIAN', 'CUSTOMER_SERVICE_STAFF')),
    -- A Clinic of the clinics module, referenced by id only (no cross-schema foreign key).
    clinic_id     uuid,
    created_at    timestamptz  not null,
    constraint staff_member_clinic_matches_role check ((role = 'ADMIN') = (clinic_id is null))
);

grant usage on schema staff to phsms_app;
-- Staff are deactivated, never deleted.
grant select, insert, update on staff.staff_member to phsms_app;
