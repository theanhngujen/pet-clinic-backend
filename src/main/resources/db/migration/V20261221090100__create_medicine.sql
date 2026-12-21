-- Medicines: the priced medicine catalog, dispensed to Pets at every Clinic.
create table catalog.medicine (
    id         uuid         primary key,
    version    bigint       not null,
    name       varchar(200) not null,
    -- Whole VND per unit dispensed.
    price      bigint       not null,
    -- A deactivated Medicine keeps its history but can no longer be prescribed.
    active     boolean      not null,
    created_at timestamptz  not null,
    constraint medicine_price_check check (price >= 0)
);

-- Medicines are deactivated, never deleted.
grant select, insert, update on catalog.medicine to phsms_app;
