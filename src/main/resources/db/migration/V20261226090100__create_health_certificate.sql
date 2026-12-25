-- Health Certificates: what a Veterinarian certified about a Pet at a Visit, for its export. Everything a printed one
-- shows is copied here when it is issued, so later changes of other records leave it as it was signed.
create table visits.health_certificate (
    id                    uuid          primary key,
    -- What people read and write down, such as HC-2026-000123.
    number                varchar(30)   not null constraint health_certificate_number_key unique,
    visit_id              uuid          not null references visits.visit (id),
    -- The Service the Visit charges for it. Each one adds its own.
    service_performed_id  uuid          not null constraint health_certificate_service_performed_id_key unique
                                        references visits.service_performed (id),
    -- The Pet and the Clinic of the Visit, records of the customers and clinics modules referenced by id only.
    pet_id                uuid          not null,
    clinic_id             uuid          not null,
    pet_name              varchar(100)  not null,
    species               varchar(3)    not null,
    breed                 varchar(100),
    sex                   varchar(6),
    date_of_birth         date,
    -- Null when the Pet had no Microchip on record.
    microchip_number      varchar(15),
    weight_kg             numeric(5, 2) not null,
    customer_name         varchar(200)  not null,
    -- E.164, such as +84901234567.
    customer_phone_number varchar(16)   not null,
    -- Null when the Customer had not given one.
    customer_address      varchar(500),
    findings              varchar(4000) not null,
    destination_country   varchar(100),
    issued_at             timestamptz   not null,
    -- Local date in Asia/Ho_Chi_Minh, after the date of issue.
    expiry_date           date          not null,
    -- The Veterinarian who issued it, referenced by id only.
    issued_by             uuid          not null,
    veterinarian_username varchar(64)   not null,
    clinic_name           varchar(200)  not null,
    clinic_address        varchar(500)  not null,
    clinic_phone          varchar(20)   not null,
    constraint health_certificate_species_check check (species in ('DOG', 'CAT')),
    constraint health_certificate_sex_check check (sex in ('MALE', 'FEMALE'))
);

-- The Health Certificates of a Pet at every Clinic, latest first.
create index health_certificate_pet_id_issued_at_idx on visits.health_certificate (pet_id, issued_at, id);

-- Counts the Health Certificates of the whole chain. A number drawn for one that is refused is left out.
create sequence visits.health_certificate_number_seq;

-- The Vaccinations of the Pet at every Clinic when the Health Certificate was issued, latest first.
create table visits.certified_vaccination (
    health_certificate_id uuid         not null references visits.health_certificate (id),
    position              integer      not null,
    vaccine_name          varchar(200) not null,
    -- Local dates in Asia/Ho_Chi_Minh.
    vaccinated_on         date         not null,
    next_due_date         date         not null,
    primary key (health_certificate_id, position),
    constraint certified_vaccination_position_check check (position >= 0)
);

-- A Health Certificate is never changed or deleted.
grant select, insert on visits.health_certificate to phsms_app;
grant select, insert on visits.certified_vaccination to phsms_app;
grant usage on sequence visits.health_certificate_number_seq to phsms_app;
