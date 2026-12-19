-- Slot Capacity: the most Appointments of one Service Category a Clinic accepts in one Time Slot.
-- A Service Category without a row cannot be booked at the Clinic, the same as a capacity of zero.
create table clinics.slot_capacity (
    clinic_id           uuid    not null references clinics.clinic (id),
    -- A Service Category of the catalog module, referenced by id only (no cross-schema foreign key).
    service_category_id uuid    not null,
    capacity            integer not null,
    primary key (clinic_id, service_category_id),
    constraint slot_capacity_capacity_check check (capacity >= 0)
);

-- Setting a Clinic's Slot Capacities replaces the rows of the Service Categories that changed.
grant select, insert, update, delete on clinics.slot_capacity to phsms_app;
