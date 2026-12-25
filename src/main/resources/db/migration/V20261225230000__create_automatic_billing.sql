-- The Service of the price list that each kind of record of a Visit is billed as, for the whole chain: recording one
-- adds that Service to the Visit. A Vaccination is not among them, as each Vaccine has its own Service.
create table catalog.automatic_billing (
    billed_record varchar(30) primary key,
    version       bigint      not null,
    -- Null while no Admin has chosen one: until then the record is refused.
    service_id    uuid        references catalog.service (id),
    constraint automatic_billing_billed_record_check check (billed_record in ('MICROCHIP_IMPLANT'))
);

-- Every kind has its row from the start, so choosing its Service is always an update.
insert into catalog.automatic_billing (billed_record, version) values ('MICROCHIP_IMPLANT', 0);

grant select, update on catalog.automatic_billing to phsms_app;
