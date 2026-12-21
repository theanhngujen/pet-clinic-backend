-- The Visits of a Pet at every Clinic, latest first, which its Customer reads as its history.
create index visit_pet_id_started_at_idx on visits.visit (pet_id, started_at);
