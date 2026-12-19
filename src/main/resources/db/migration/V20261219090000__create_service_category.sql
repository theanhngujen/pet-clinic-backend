-- Catalog: the chain-wide Service Categories, shared by every Clinic.
create schema catalog;

create table catalog.service_category (
    id         uuid         primary key,
    version    bigint       not null,
    name       varchar(200) not null,
    -- A deactivated Service Category keeps its history but can no longer be booked.
    active     boolean      not null,
    created_at timestamptz  not null
);

grant usage on schema catalog to phsms_app;
-- Service Categories are deactivated, never deleted.
grant select, insert, update on catalog.service_category to phsms_app;
