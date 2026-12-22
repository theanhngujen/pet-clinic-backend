-- The No-Show job runs as the jobs role: it marks Appointments still Booked 30 minutes after their Time Slot started
-- and frees their places in it.
grant usage on schema scheduling to phsms_jobs;
grant select, update on scheduling.appointment to phsms_jobs;
grant select, update on scheduling.slot_usage to phsms_jobs;

-- The Appointments the job looks for every minute, however many past ones there are.
create index appointment_starts_at_booked_idx on scheduling.appointment (starts_at) where state = 'BOOKED';
