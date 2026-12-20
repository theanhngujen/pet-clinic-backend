-- A Clinic's Appointments of one day, for its daily schedule.
create index appointment_clinic_id_starts_at_idx on scheduling.appointment (clinic_id, starts_at);
