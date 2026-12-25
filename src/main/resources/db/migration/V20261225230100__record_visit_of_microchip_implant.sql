-- The Visit a Microchip was implanted at, and the Clinic of that Visit, both referenced by id only. Both are null for one
-- implanted elsewhere, as every Microchip recorded so far. The Pet was at the Visit that day, so the date is known.
alter table customers.pet
    add column microchip_visit_id uuid,
    add column microchip_clinic_id uuid,
    add constraint pet_microchip_visit_check check (
        num_nulls(microchip_visit_id, microchip_clinic_id) = 2
        or num_nulls(microchip_visit_id, microchip_clinic_id, microchip_implanted_on) = 0
    );
