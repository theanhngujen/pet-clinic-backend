package vn.phsms.identity.internal.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import vn.phsms.identity.internal.session.AuthSession.Refresh;

/** One session and its refresh-token family (SDS 06 §2.2–2.3, Q42, Q09). */
class AuthSessionTest {

    private static final Instant T0 = Instant.parse("2026-12-12T08:00:00Z");
    private static final Duration IDLE = Duration.ofMinutes(30);
    private static final Duration ABSOLUTE = Duration.ofHours(12);

    private static AuthSession started() {
        return AuthSession.start(UUID.randomUUID(), UUID.randomUUID(), ContextType.STAFF, List.of("pwd"), T0, IDLE,
                ABSOLUTE);
    }

    @Test
    void aSessionStartsWithIdleAndAbsoluteLimits() {
        AuthSession session = started();

        assertThat(session.idleExpiresAt()).isEqualTo(T0.plus(IDLE));
        assertThat(session.absoluteExpiresAt()).isEqualTo(T0.plus(ABSOLUTE));
        assertThat(session.authTime()).isEqualTo(T0);
    }

    @Test
    void theIdleLimitNeverPassesTheAbsoluteLimit() {
        AuthSession session = AuthSession.start(UUID.randomUUID(), UUID.randomUUID(), ContextType.OWNER,
                List.of("pwd"), T0, Duration.ofDays(30), Duration.ofDays(7));

        assertThat(session.idleExpiresAt()).isEqualTo(T0.plus(Duration.ofDays(7)));
    }

    @Test
    void anUnusedTokenRotatesAndMovesTheIdleLimit() {
        AuthSession session = started();
        Instant later = T0.plus(Duration.ofMinutes(20));

        Refresh result = session.refresh(false, later, IDLE);

        assertThat(result).isEqualTo(Refresh.ROTATED);
        assertThat(session.idleExpiresAt()).isEqualTo(later.plus(IDLE));
    }

    @Test
    void aUsedTokenEndsTheFamilyOnce() {
        AuthSession session = started();

        assertThat(session.refresh(true, T0, IDLE)).isEqualTo(Refresh.REUSE_DETECTED);
        assertThat(session.revokedAt()).isEqualTo(T0);
        assertThat(session.revokeReason()).isEqualTo("REFRESH_TOKEN_REUSE");
        assertThat(session.refresh(true, T0.plusSeconds(1), IDLE)).isEqualTo(Refresh.ENDED);
    }

    @Test
    void aSessionPastItsIdleOrAbsoluteLimitCannotRefresh() {
        assertThat(started().refresh(false, T0.plus(IDLE), IDLE)).isEqualTo(Refresh.ENDED);
        AuthSession kept = started();
        for (int i = 1; i <= 24; i++) {
            kept.refresh(false, T0.plus(Duration.ofMinutes(29L * i)), IDLE);
        }
        assertThat(kept.refresh(false, T0.plus(ABSOLUTE), IDLE)).isEqualTo(Refresh.ENDED);
    }

    @Test
    void logoutEndsTheSessionOnce() {
        AuthSession session = started();

        assertThat(session.end(T0)).isTrue();
        assertThat(session.revokeReason()).isEqualTo("LOGOUT");
        assertThat(session.end(T0.plusSeconds(1))).isFalse();
        assertThat(session.refresh(false, T0.plusSeconds(2), IDLE)).isEqualTo(Refresh.ENDED);
    }

    @Test
    void aPasswordResetOrTheUserEndsTheSessionWithTheirReason() {
        AuthSession reset = started();
        AuthSession revoked = started();

        assertThat(reset.endForPasswordReset(T0)).isTrue();
        assertThat(reset.revokeReason()).isEqualTo("PASSWORD_RESET");
        assertThat(revoked.endByUser(T0)).isTrue();
        assertThat(revoked.revokeReason()).isEqualTo("USER_REVOKED");
        // The first reason stays.
        assertThat(revoked.endForPasswordReset(T0.plusSeconds(1))).isFalse();
        assertThat(revoked.revokeReason()).isEqualTo("USER_REVOKED");
    }

    @Test
    void aStepUpCountsForFiveMinutes() {
        AuthSession session = started();
        Instant at = T0.plus(Duration.ofMinutes(3));

        assertThat(session.stepUp(at)).isEqualTo(at.plus(Duration.ofMinutes(5)));
        assertThat(session.stepUpAt()).isEqualTo(at);
        assertThat(AuthSession.steppedUp(session.stepUpAt(), at.plus(Duration.ofMinutes(5)).minusMillis(1))).isTrue();
        assertThat(AuthSession.steppedUp(session.stepUpAt(), at.plus(Duration.ofMinutes(5)))).isFalse();
        assertThat(AuthSession.steppedUp(null, at)).isFalse();
    }

    @Test
    void anEndedSessionCannotStepUp() {
        AuthSession session = started();
        session.end(T0);

        assertThatThrownBy(() -> session.stepUp(T0.plusSeconds(1))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> started().stepUp(T0.plus(IDLE))).isInstanceOf(IllegalStateException.class);
    }
}
