-- Prescribed Medicines: the lines of the Prescription a Veterinarian writes at a Visit. Each Medicine is dispensed at
-- the Clinic, so the Visit charges its quantity at the unit price it had then; a later change of the catalog leaves it
-- as it is.
create table visits.prescribed_medicine (
    id            uuid         primary key,
    visit_id      uuid         not null references visits.visit (id),
    -- A Medicine of the catalog module, referenced by id only, with the name it had when it was prescribed.
    medicine_id   uuid         not null,
    medicine_name varchar(200) not null,
    dosage        varchar(500) not null,
    -- Units dispensed.
    quantity      integer      not null,
    -- Whole VND per unit when it was prescribed.
    unit_price    bigint       not null,
    -- The Veterinarian who prescribed it, referenced by id only.
    prescribed_by uuid         not null,
    prescribed_at timestamptz  not null,
    constraint prescribed_medicine_quantity_check check (quantity > 0),
    constraint prescribed_medicine_unit_price_check check (unit_price >= 0)
);

-- The Prescription of a Visit, in the order it was written.
create index prescribed_medicine_visit_id_idx on visits.prescribed_medicine (visit_id, prescribed_at);

-- Prescribed Medicines are never changed or deleted.
grant select, insert on visits.prescribed_medicine to phsms_app;
