-- Surgeries: each operation on a Pet during a Visit. The surgeon starts one, and finishes it with what was done. Its
-- texts change until the Visit is completed.
create table visits.surgery (
    id          uuid          primary key,
    version     bigint        not null,
    visit_id    uuid          not null references visits.visit (id),
    -- The Veterinarian who operates, referenced by id only (no cross-schema foreign key).
    surgeon_id  uuid          not null,
    started_at  timestamptz   not null,
    -- Null until it is finished, as everything below.
    finished_at timestamptz,
    -- Seen by staff only, never by the Customer.
    anesthetic  varchar(4000),
    -- What was done. Seen by staff only, never by the Customer.
    description varchar(4000),
    -- For the Customer to follow at home.
    aftercare   varchar(4000),
    -- The Veterinarian who last wrote the texts, referenced by id only: another one than the surgeon only when the
    -- surgeon no longer worked at the Clinic.
    written_by  uuid,
    constraint surgery_finished_check check (num_nulls(finished_at, description, written_by) in (0, 3)),
    constraint surgery_optional_texts_check check (
        finished_at is not null or (anesthetic is null and aftercare is null)
    )
);

-- The Surgeries of a Visit, in the order they were started.
create index surgery_visit_id_idx on visits.surgery (visit_id, started_at);

-- Surgeries are never deleted.
grant select, insert, update on visits.surgery to phsms_app;
