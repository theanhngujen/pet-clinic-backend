-- Visits: the occasions on which a Pet is actually present at a Clinic.
create schema visits;

create table visits.visit (
    id              uuid         primary key,
    version         bigint       not null,
    -- Records of the scheduling, customers, clinics and staff modules, referenced by id only (no cross-schema foreign
    -- keys). A walk-in or an Emergency Visit has no Appointment, and an Appointment starts one Visit.
    appointment_id  uuid         unique,
    customer_id     uuid         not null,
    pet_id          uuid         not null,
    clinic_id       uuid         not null,
    veterinarian_id uuid         not null,
    emergency       boolean      not null,
    state           varchar(9)   not null,
    weight_kg       numeric(5, 2),
    started_at      timestamptz  not null,
    completed_at    timestamptz,
    constraint visit_state_check check (state in ('OPEN', 'COMPLETED')),
    constraint visit_emergency_without_appointment_check check (not (emergency and appointment_id is not null)),
    constraint visit_weight_kg_check check (weight_kg > 0),
    constraint visit_completed_check
        check ((state = 'COMPLETED') = (completed_at is not null) and (state = 'OPEN' or weight_kg is not null))
);

-- The open Visits of a Clinic, in the order they started.
create index visit_clinic_id_started_at_open_idx on visits.visit (clinic_id, started_at) where state = 'OPEN';

grant usage on schema visits to phsms_app;
-- Visits are never deleted.
grant select, insert, update on visits.visit to phsms_app;
