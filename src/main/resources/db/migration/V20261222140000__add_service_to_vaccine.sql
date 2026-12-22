-- The Service of the price list each Vaccination of a Vaccine is billed as. Required from the start: a database that
-- already holds Vaccines cannot guess theirs, so this migration refuses to run on it.
alter table catalog.vaccine
    add column service_id uuid not null references catalog.service (id);
