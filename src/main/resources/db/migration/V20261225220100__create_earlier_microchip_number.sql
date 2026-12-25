-- The numbers a Pet's Microchip had on record before they were corrected. The current one is on the Pet itself.
create table customers.earlier_microchip_number (
    id          uuid         primary key,
    pet_id      uuid         not null references customers.pet (id),
    number      varchar(15)  not null,
    -- The staff member who corrected it, referenced by id only.
    replaced_by uuid         not null,
    replaced_at timestamptz  not null,
    reason      varchar(500) not null
);

create index earlier_microchip_number_pet_id_idx on customers.earlier_microchip_number (pet_id);

-- Earlier numbers are never changed or deleted.
grant select, insert on customers.earlier_microchip_number to phsms_app;
