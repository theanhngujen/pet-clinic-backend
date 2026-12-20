-- How many Appointments of one Service Category take a place in one Time Slot of a Clinic: the Booked and CheckedIn
-- ones. A Time Slot without a row has none. Booking raises the number in one statement, and only while it is below the
-- Slot Capacity, so two Customers never take the last place. It may exceed a Slot Capacity that was lowered later.
create table scheduling.slot_usage (
    clinic_id           uuid      not null,
    service_category_id uuid      not null,
    starts_at           timestamp not null,
    places_taken        integer   not null,
    primary key (clinic_id, service_category_id, starts_at),
    constraint slot_usage_places_taken_check check (places_taken >= 0)
);

grant select, insert, update on scheduling.slot_usage to phsms_app;
