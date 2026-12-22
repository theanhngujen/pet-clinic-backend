package vn.phsms.visits.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.visits.entity.PrescribedMedicine;
import vn.phsms.visits.entity.Visit;

/**
 * A Visit with its Prescription, in the order it was written, and the current names of the records it refers to.
 * {@code customerName} is null for a Customer who signed up in the app and has not given it yet. {@code usernames}
 * holds at least the username of its Veterinarian and of the author of each of its Addenda.
 */
public record NamedVisit(
        Visit visit,
        List<PrescribedMedicine> prescription,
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
