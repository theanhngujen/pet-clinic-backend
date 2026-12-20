-- Scheduling: Appointments, the promises to bring a Pet to a Clinic in a Time Slot for a Service Category.
create schema scheduling;

create table scheduling.appointment (
    id                  uuid         primary key,
    version             bigint       not null,
    -- Records of the customers, clinics and catalog modules, referenced by id only (no cross-schema foreign keys).
    customer_id         uuid         not null,
    pet_id              uuid         not null,
    clinic_id           uuid         not null,
    service_category_id uuid         not null,
    -- The start of the Time Slot, local time in Asia/Ho_Chi_Minh like the Opening Hours.
    starts_at           timestamp    not null,
    state               varchar(10)  not null,
    -- What the Customer wants the Clinic to know. It is not an Internal Note: the Customer reads it too.
    note                varchar(500),
    created_at          timestamptz  not null,
    constraint appointment_state_check
        check (state in ('BOOKED', 'CHECKED_IN', 'COMPLETED', 'CANCELLED', 'NO_SHOW'))
);

-- A Customer's upcoming and past Appointments, in order.
create index appointment_customer_id_starts_at_idx on scheduling.appointment (customer_id, starts_at, id);

-- A Pet is in one place at a time, whatever the Clinic or Service Category.
create unique index appointment_pet_id_starts_at_key on scheduling.appointment (pet_id, starts_at)
    where state in ('BOOKED', 'CHECKED_IN');

grant usage on schema scheduling to phsms_app;
-- Appointments are cancelled, never deleted.
grant select, insert, update on scheduling.appointment to phsms_app;
