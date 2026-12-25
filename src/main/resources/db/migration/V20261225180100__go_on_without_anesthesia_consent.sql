-- A Veterinarian's decision that the Visit goes on without an Anesthesia Consent, made at most once: who decided, when
-- and why. It is not an Anesthesia Consent, and stays when one is recorded afterwards.
alter table visits.visit
    -- A Veterinarian of the staff module, referenced by id only (no cross-schema foreign key).
    add column without_anesthesia_consent_decided_by uuid,
    add column without_anesthesia_consent_decided_at timestamptz,
    add column without_anesthesia_consent_reason     varchar(500),
    add constraint visit_without_anesthesia_consent_check check (
        num_nulls(
            without_anesthesia_consent_decided_by,
            without_anesthesia_consent_decided_at,
            without_anesthesia_consent_reason
        ) in (0, 3)
    );
