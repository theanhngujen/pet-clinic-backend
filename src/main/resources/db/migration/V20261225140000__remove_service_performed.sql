-- Staff remove a Service performed from an open Visit when it was added by mistake or not done after all. The row stays,
-- with the staff member who removed it, referenced by id only, and when; nothing else shows it from then on.
alter table visits.service_performed
    add column removed_by uuid,
    add column removed_at timestamptz,
    add constraint service_performed_removal_check check ((removed_by is null) = (removed_at is null));

-- Whether staff added it themselves. Otherwise it came with another record of the Visit, such as a Vaccination, and
-- stays while that record does.
alter table visits.service_performed add column added_by_hand boolean not null default true;
alter table visits.service_performed alter column added_by_hand drop default;

-- A Vaccination so far added its Service right after itself, by the same Veterinarian in the same transaction.
update visits.service_performed
set added_by_hand = false
where id in (
    select (
        select performed.id
        from visits.service_performed performed
        where performed.visit_id = vaccination.visit_id
          and performed.added_by = vaccination.vaccinated_by
          and performed.added_at >= vaccination.vaccinated_at
        order by performed.added_at, performed.id
        limit 1
    )
    from visits.vaccination
);
