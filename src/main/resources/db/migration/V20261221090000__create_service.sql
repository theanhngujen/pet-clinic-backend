-- Services: the specific priced items of the chain-wide price list, each in one Service Category.
create table catalog.service (
    id                  uuid         primary key,
    version             bigint       not null,
    service_category_id uuid         not null references catalog.service_category (id),
    name                varchar(200) not null,
    -- Whole VND. Null for a Service priced by Weight Tiers instead.
    price               bigint,
    -- A deactivated Service keeps its history but can no longer be added to a Visit.
    active              boolean      not null,
    created_at          timestamptz  not null,
    constraint service_price_check check (price >= 0)
);

-- Services are deactivated, never deleted.
grant select, insert, update on catalog.service to phsms_app;

-- Weight Tiers: the prices of a grooming Service by Pet weight, from min_weight_kg up to, but not including,
-- max_weight_kg. Together they cover every weight once: the first starts at zero, each next one starts where the one
-- before ends, and only the last has no max_weight_kg.
create table catalog.weight_tier (
    service_id    uuid          not null references catalog.service (id),
    min_weight_kg numeric(5, 2) not null,
    max_weight_kg numeric(5, 2),
    -- Whole VND.
    price         bigint        not null,
    primary key (service_id, min_weight_kg),
    constraint weight_tier_range_check check (min_weight_kg >= 0 and max_weight_kg > min_weight_kg),
    constraint weight_tier_price_check check (price >= 0)
);

-- Editing a Service replaces its Weight Tiers.
grant select, insert, update, delete on catalog.weight_tier to phsms_app;
