-- Clinics: the physical locations of the chain.
create schema clinics;

create table clinics.clinic (
    id         uuid         primary key,
    version    bigint       not null,
    name       varchar(200) not null,
    address    varchar(500) not null,
    phone      varchar(20)  not null,
    -- A deactivated Clinic keeps its history but accepts no Appointments.
    active     boolean      not null,
    created_at timestamptz  not null
);

grant usage on schema clinics to phsms_app;
-- Clinics are deactivated, never deleted.
grant select, insert, update on clinics.clinic to phsms_app;
