-- Vaccines: the vaccine types of the catalog, each for one species.
create table catalog.vaccine (
    id                      uuid         primary key,
    version                 bigint       not null,
    name                    varchar(200) not null,
    species                 varchar(3)   not null,
    -- The Next Due Date of a Vaccination defaults to its date plus this many days.
    next_dose_interval_days integer      not null,
    -- A deactivated Vaccine keeps its history but can no longer be given.
    active                  boolean      not null,
    created_at              timestamptz  not null,
    constraint vaccine_species_check check (species in ('DOG', 'CAT')),
    constraint vaccine_next_dose_interval_days_check check (next_dose_interval_days > 0)
);

-- Vaccines are deactivated, never deleted.
grant select, insert, update on catalog.vaccine to phsms_app;
