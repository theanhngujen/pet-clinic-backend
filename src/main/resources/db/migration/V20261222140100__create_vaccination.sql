-- Vaccinations: the Vaccines given to a Pet at its Visits. All of one Pet over time are its Vaccination Record.
create table visits.vaccination (
    id            uuid         primary key,
    visit_id      uuid         not null references visits.visit (id),
    -- The Pet of the Visit, a record of the customers module referenced by id only.
    pet_id        uuid         not null,
    -- A Vaccine of the catalog module, referenced by id only, with the name it had when it was given.
    vaccine_id    uuid         not null,
    vaccine_name  varchar(200) not null,
    -- The Veterinarian who gave it, referenced by id only.
    vaccinated_by uuid         not null,
    vaccinated_at timestamptz  not null,
    -- Local date in Asia/Ho_Chi_Minh. It is no longer due once the Pet has a later Vaccination of the same Vaccine,
    -- by (vaccinated_at, id); that is read from the rows, never stored.
    next_due_date date         not null
);

-- The Vaccination Record of a Pet at every Clinic, latest first.
create index vaccination_pet_id_vaccinated_at_idx on visits.vaccination (pet_id, vaccinated_at, id);

-- Vaccinations are never changed or deleted.
grant select, insert on visits.vaccination to phsms_app;
