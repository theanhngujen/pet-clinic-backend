-- Anesthesia Consents: what a Customer signed on paper before anesthesia, one in force for a whole Visit. Recording
-- another one while the Visit is open replaces it; the earlier one stays.
create table visits.anesthesia_consent (
    id          uuid         primary key,
    visit_id    uuid         not null references visits.visit (id),
    signer_name varchar(200) not null,
    -- Local date and time in Asia/Ho_Chi_Minh, as on the paper.
    signed_at   timestamp    not null,
    -- The key of the photo of the signed paper in object storage.
    photo_key   varchar(200) not null,
    -- The staff member who recorded it, referenced by id only.
    recorded_by uuid         not null,
    recorded_at timestamptz  not null,
    -- When a later one took its place; null for the one in force.
    replaced_at timestamptz
);

-- A Visit has at most one in force.
create unique index anesthesia_consent_visit_id_in_force_key on visits.anesthesia_consent (visit_id)
    where replaced_at is null;

-- The Anesthesia Consents of a Visit, replaced ones included.
create index anesthesia_consent_visit_id_idx on visits.anesthesia_consent (visit_id);

-- Anesthesia Consents are never deleted.
grant select, insert, update on visits.anesthesia_consent to phsms_app;
