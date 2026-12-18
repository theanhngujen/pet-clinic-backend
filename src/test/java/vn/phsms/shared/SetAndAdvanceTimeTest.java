package vn.phsms.shared;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import vn.phsms.support.ApiTest;

class SetAndAdvanceTimeTest extends ApiTest {

    @Test
    void api_reads_the_time_from_the_fake_clock_when_it_is_set_and_advanced() {
        // given
        clock.set(Instant.parse("2026-03-10T08:15:00Z"));

        // when
        var beforeAdvancing =
                asFirstAdmin().get().uri("/api/v1/no-such-resource").exchange();
        clock.advance(Duration.ofMinutes(30));
        var afterAdvancing =
                asFirstAdmin().get().uri("/api/v1/no-such-resource").exchange();

        // then
        beforeAdvancing.expectBody().jsonPath("$.timestamp").isEqualTo("2026-03-10T08:15:00Z");
        afterAdvancing.expectBody().jsonPath("$.timestamp").isEqualTo("2026-03-10T08:45:00Z");
    }
}
