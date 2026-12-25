-- A Health Certificate is billed as one Service for the whole chain, as a Microchip implant is.
alter table catalog.automatic_billing
    drop constraint automatic_billing_billed_record_check,
    add constraint automatic_billing_billed_record_check
        check (billed_record in ('MICROCHIP_IMPLANT', 'HEALTH_CERTIFICATE'));

insert into catalog.automatic_billing (billed_record, version) values ('HEALTH_CERTIFICATE', 0);
