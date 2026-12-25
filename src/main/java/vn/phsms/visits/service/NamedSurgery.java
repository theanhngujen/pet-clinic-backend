package vn.phsms.visits.service;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.visits.entity.Surgery;

/**
 * A Surgery with the current usernames of its surgeon and of the Veterinarian who last wrote its texts.
 * {@code writtenByUsername} is null until it is finished.
 */
public record NamedSurgery(
        Surgery surgery, String surgeonUsername, @Nullable String writtenByUsername) {

    /** Takes the names from these usernames, which hold at least those of both Veterinarians. */
    static NamedSurgery of(Surgery surgery, Map<UUID, String> usernames) {
        return new NamedSurgery(
                surgery,
                Objects.requireNonNull(usernames.get(surgery.surgeonId()), "Staff members are never deleted"),
                surgery.writtenBy().map(usernames::get).orElse(null));
    }
}
