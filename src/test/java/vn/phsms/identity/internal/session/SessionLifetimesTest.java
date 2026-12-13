package vn.phsms.identity.internal.session;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;

/** Q42 per-context limits: owner 30 d / 90 d, staff 30 min / 12 h, platform 15 min / 8 h. */
class SessionLifetimesTest {

    private final SessionLifetimes lifetimes = new SessionLifetimes(Duration.ofDays(30), Duration.ofDays(90),
            Duration.ofMinutes(30), Duration.ofHours(12), Duration.ofMinutes(15), Duration.ofHours(8));

    @Test
    void eachContextHasItsOwnLimits() {
        assertThat(lifetimes.idle(ContextType.OWNER)).isEqualTo(Duration.ofDays(30));
        assertThat(lifetimes.absolute(ContextType.OWNER)).isEqualTo(Duration.ofDays(90));
        assertThat(lifetimes.idle(ContextType.STAFF)).isEqualTo(Duration.ofMinutes(30));
        assertThat(lifetimes.absolute(ContextType.STAFF)).isEqualTo(Duration.ofHours(12));
        assertThat(lifetimes.idle(ContextType.PLATFORM)).isEqualTo(Duration.ofMinutes(15));
        assertThat(lifetimes.absolute(ContextType.PLATFORM)).isEqualTo(Duration.ofHours(8));
    }
}
