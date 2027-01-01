package com.phs.visits.service;

import com.phs.visits.entity.PrescribedMedicine;
import com.phs.visits.entity.Visit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A Visit with its Prescription, in the order it was written, its Surgeries, in the order they were started, and the
 * current names of the records it refers to. {@code customerName} is null for a Customer who signed up in the app and
 * has not given it yet. {@code usernames} holds at least the username of its Veterinarian, of the author of each of its
 * Addenda, and of the Veterinarian who decided that it goes on without an Anesthesia Consent, if any.
 */
public record NamedVisit(
        Visit visit,
        List<PrescribedMedicine> prescription,
        List<NamedSurgery> surgeries,
        @Nullable String customerName,
        String petName,
        String clinicName,
        Map<UUID, String> usernames) {

    public String veterinarianUsername() {
        return usernameOf(visit.veterinarianId());
    }

    public String usernameOf(UUID staffMemberId) {
        return Objects.requireNonNull(usernames.get(staffMemberId), "Staff members are never deleted");
    }
}
