package vn.phsms.auth.repository;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import vn.phsms.auth.entity.SignIn;

public interface SignInRepository extends JpaRepository<SignIn, UUID> {

    /** Revokes every Sign-In of this person that is not revoked yet, and returns how many were. */
    @Modifying
    @Query("update SignIn signIn set signIn.revokedAt = :now"
            + " where signIn.personId = :personId and signIn.revokedAt is null")
    int revokeAllOf(UUID personId, Instant now);

    /** Revokes the Sign-Ins of this person that began before {@code end} and are not revoked yet, and counts them. */
    @Modifying
    @Query("update SignIn signIn set signIn.revokedAt = :now"
            + " where signIn.personId = :personId and signIn.startedAt < :end and signIn.revokedAt is null")
    int revokeAllOfStartedBefore(UUID personId, Instant end, Instant now);
}
