-- Pets: the dogs and cats of a Customer. Each belongs to exactly one Customer.
create table customers.pet (
    id            uuid         primary key,
    version       bigint       not null,
    customer_id   uuid         not null references customers.customer (id),
    name          varchar(100) not null,
    species       varchar(3)   not null,
    -- Unknown to the Customer or the front desk until given.
    breed         varchar(100),
    sex           varchar(6),
    date_of_birth date,
    -- Deceased and no-longer-owned Pets are kept: Visits and Invoices refer to them.
    status        varchar(15)  not null,
    created_at    timestamptz  not null,
    constraint pet_species_check check (species in ('DOG', 'CAT')),
    constraint pet_sex_check check (sex in ('MALE', 'FEMALE')),
    constraint pet_status_check check (status in ('ACTIVE', 'DECEASED', 'NO_LONGER_OWNED'))
);

create index pet_customer_id_idx on customers.pet (customer_id);

-- Pets are never deleted.
grant select, insert, update on customers.pet to phsms_app;
