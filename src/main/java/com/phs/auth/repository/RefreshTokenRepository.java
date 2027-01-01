package com.phs.auth.repository;

import com.phs.auth.entity.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /** Deletes the refresh tokens that expired at {@code latestExpiry} or earlier, and counts them. */
    @Modifying
    @Query("delete from RefreshToken token where token.expiresAt <= :latestExpiry")
    int deleteExpiredBy(Instant latestExpiry);
}
