-- The Visits of a Clinic on one day, open and completed, in the order they started.
create index visit_clinic_id_started_at_idx on visits.visit (clinic_id, started_at);
