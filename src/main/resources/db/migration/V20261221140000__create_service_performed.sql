-- Services performed: the Services of the catalog done for a Pet at a Visit, each at the price it had then. A later
-- change of the catalog leaves them as they are, so the Invoice of the Visit charges what the Customer was told.
create table visits.service_performed (
    id                     uuid         primary key,
    version                bigint       not null,
    visit_id               uuid         not null references visits.visit (id),
    -- A Service of the catalog module, referenced by id only, with the name it had when it was performed.
    service_id             uuid         not null,
    service_name           varchar(200) not null,
    -- Whole VND: the catalog price, or the Weight Tier price for the weight of the Visit, when it was performed.
    list_price             bigint       not null,
    -- Whole VND: what the Visit charges for it, which a Veterinarian may set apart from the list price with a reason.
    price                  bigint       not null,
    price_override_reason  varchar(500),
    -- Whether the list price comes from a Weight Tier: correcting the weight of the Visit then prices it again.
    priced_by_weight       boolean      not null,
    -- The staff member who added it, referenced by id only.
    added_by               uuid         not null,
    added_at               timestamptz  not null,
    -- The Veterinarian who last overrode the price, referenced by id only.
    price_overridden_by    uuid,
    constraint service_performed_list_price_check check (list_price >= 0),
    constraint service_performed_price_check check (price >= 0),
    constraint service_performed_override_check
        check ((price_override_reason is null) = (price_overridden_by is null))
);

-- The Services performed at a Visit, in the order they were added.
create index service_performed_visit_id_idx on visits.service_performed (visit_id, added_at);

-- Services performed are never deleted.
grant select, insert, update on visits.service_performed to phsms_app;
