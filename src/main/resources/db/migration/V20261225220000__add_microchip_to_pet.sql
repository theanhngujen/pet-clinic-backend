-- The Microchip a Pet carries: its number, and the date it was implanted when that is known. Both are null while the
-- Pet has none on record.
alter table customers.pet
    add column microchip_number varchar(15),
    add column microchip_implanted_on date,
    add constraint pet_microchip_number_check check (microchip_number ~ '^[0-9]{15}$'),
    add constraint pet_microchip_implanted_on_check check (
        microchip_number is not null or microchip_implanted_on is null
    );

-- No two active Pets have the same number. A Pet that is no longer active keeps its number and frees it for another.
create unique index pet_microchip_number_active_key on customers.pet (microchip_number) where status = 'ACTIVE';

-- Staff find a Pet by the number the scanner shows, also one that is no longer active.
create index pet_microchip_number_idx on customers.pet (microchip_number);
