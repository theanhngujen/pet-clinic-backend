-- A Veterinarian revokes a wrong Health Certificate, at most once: who did, when and why. It stays readable as revoked.
alter table visits.health_certificate
    -- A Veterinarian of the staff module, referenced by id only (no cross-schema foreign key).
    add column revoked_by        uuid,
    add column revoked_at        timestamptz,
    -- Seen by staff only, never by the Customer.
    add column revocation_reason varchar(500),
    add constraint health_certificate_revocation_check check (
        num_nulls(revoked_by, revoked_at, revocation_reason) in (0, 3)
    );

-- Only these columns, so what was certified still never changes.
grant update (revoked_by, revoked_at, revocation_reason) on visits.health_certificate to phsms_app;
