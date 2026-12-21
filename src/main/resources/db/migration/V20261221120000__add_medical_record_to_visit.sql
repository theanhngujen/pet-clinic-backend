-- The Medical Record of a Visit: written while the Visit is open, locked once it is completed.
alter table visits.visit
    add column symptoms       varchar(4000),
    add column diagnosis      varchar(4000),
    add column treatment_plan varchar(4000),
    -- Seen by staff only, never by the Customer.
    add column internal_note  varchar(4000);

-- Addenda: the timestamped notes Veterinarians add to a locked Medical Record, in the order they were added.
create table visits.addendum (
    visit_id  uuid          not null references visits.visit (id),
    position  integer       not null,
    -- A Veterinarian of the staff module, referenced by id only (no cross-schema foreign key).
    author_id uuid          not null,
    text      varchar(4000) not null,
    added_at  timestamptz   not null,
    primary key (visit_id, position),
    constraint addendum_position_check check (position >= 0)
);

-- A Pet's Visits at every Clinic, latest started first.
create index visit_pet_id_started_at_idx on visits.visit (pet_id, started_at);

-- An Addendum is never changed or removed.
grant select, insert on visits.addendum to phsms_app;
