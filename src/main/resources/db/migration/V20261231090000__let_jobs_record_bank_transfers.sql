-- The job that asks PayOS about Payment Links runs as the jobs role: it marks them and their Invoices paid.
grant usage on schema billing to phs_jobs;
grant select, update on billing.invoice to phs_jobs;
grant select, update on billing.payment_link to phs_jobs;

-- The open Payment Links the job looks for every 5 minutes, however many older ones were never paid.
create index payment_link_created_at_open_idx on billing.payment_link (created_at) where state = 'OPEN';
