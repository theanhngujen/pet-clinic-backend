-- The Admin reports run as the report role, the one role that reads the schemas of several modules (ADR 0004).
grant usage on schema billing, catalog, clinics, customers, visits to phsms_report;
grant select on
    billing.invoice,
    catalog.service,
    catalog.service_category,
    clinics.clinic,
    customers.customer,
    customers.pet,
    visits.service_performed,
    visits.vaccination,
    visits.visit
    to phsms_report;

-- The payments, the Refunds and the Visits of a range of dates at every Clinic.
create index invoice_paid_at_idx on billing.invoice (paid_at);
create index invoice_refunded_at_idx on billing.invoice (refunded_at) where refunded_at is not null;
create index visit_started_at_idx on visits.visit (started_at);
