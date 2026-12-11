package vn.phsms.identity.internal.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

import vn.phsms.support.ApiIT;

/**
 * L2 tests at the Session module's interface (STP §3): real PostgreSQL, the test clock, no HTTP. They cover
 * the cases the STD does not name; the L4 tests in {@code identity/*IT} cover the TC rows.
 */
@Tag("NFR-SEC-12")
class SessionsIT extends ApiIT {

    private static final ClientDetails CLIENT = new ClientDetails("ip-hash", "test-agent");

    @Autowired
    private Sessions sessions;

    @Autowired
    private TransactionTemplate transactions;

    private Instant start;
    private UUID userId;

    @BeforeEach
    void account() throws SQLException {
        start = clock.instant();
        String phone = activeAccount();
        try (var c = connectAsOwner(); var st = c.prepareStatement("select user_id from iam.user_contact where value = ?")) {
            st.setString(1, phone);
            try (var rs = st.executeQuery()) {
                rs.next();
                userId = rs.getObject(1, UUID.class);
            }
        }
    }

    @AfterEach
    void rewindClock() {
        clock.set(start);
    }

    private SessionGrant startSession() {
        return transactions.execute(tx -> sessions.start(userId, CLIENT));
    }

    private static <T> T accepted(Sessions.Result<T> result) {
        assertThat(result).isInstanceOf(Sessions.Result.Accepted.class);
        return ((Sessions.Result.Accepted<T>) result).value();
    }

    private static SessionRejection rejection(Sessions.Result<?> result) {
        assertThat(result).isInstanceOf(Sessions.Result.Rejected.class);
        return ((Sessions.Result.Rejected<?>) result).reason();
    }

    @Test
    void startRequiresTheCallersTransaction() {
        assertThatThrownBy(() -> sessions.start(userId, CLIENT)).isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void grantCarriesBothTokensAndTheirExpiries() {
        Instant now = clock.instant();

        SessionGrant grant = startSession();

        assertThat(grant.contextType()).isEqualTo(ContextType.OWNER);
        assertThat(grant.accessExpiresAt()).isEqualTo(now.plus(Duration.ofMinutes(5)));
        assertThat(grant.refreshExpiresAt()).isEqualTo(now.plus(Duration.ofDays(30)));
        VerifiedSession verified = accepted(sessions.verify(grant.accessToken()));
        assertThat(verified.userId()).isEqualTo(userId);
        assertThat(verified.contextType()).isEqualTo(ContextType.OWNER);
        assertThat(verified.amr()).containsExactly("pwd");
        assertThat(verified.authTime()).isEqualTo(now);
    }

    @Test
    void refreshKeepsTheSessionAndItsAuthTime() {
        SessionGrant first = startSession();
        VerifiedSession before = accepted(sessions.verify(first.accessToken()));
        clock.advance(Duration.ofDays(1));

        SessionGrant second = accepted(sessions.refresh(first.refreshToken()));

        VerifiedSession after = accepted(sessions.verify(second.accessToken()));
        assertThat(after.sessionId()).isEqualTo(before.sessionId());
        assertThat(after.authTime()).isEqualTo(before.authTime());
        assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());
    }

    @Test
    void idleExpiryNeverPassesTheAbsoluteExpiry() {
        SessionGrant grant = startSession();
        Instant absolute = clock.instant().plus(Duration.ofDays(90));
        for (int day = 29; day < 90; day += 29) {
            clock.set(start.plus(Duration.ofDays(day)));
            grant = accepted(sessions.refresh(grant.refreshToken()));
        }

        assertThat(grant.refreshExpiresAt()).isEqualTo(absolute);
        clock.set(absolute);
        assertThat(rejection(sessions.refresh(grant.refreshToken()))).isEqualTo(SessionRejection.ENDED);
    }

    @Test
    void missingOrUnknownRefreshTokenIsInvalid() {
        assertThat(rejection(sessions.refresh(null))).isEqualTo(SessionRejection.INVALID);
        assertThat(rejection(sessions.refresh("not-a-token"))).isEqualTo(SessionRejection.INVALID);
        sessions.end(null);
        sessions.end("not-a-token");
    }

    @Test
    void endedSessionCannotBeRefreshedEvenWithAnUnusedToken() {
        SessionGrant grant = startSession();

        sessions.end(grant.refreshToken());

        assertThat(rejection(sessions.refresh(grant.refreshToken()))).isEqualTo(SessionRejection.ENDED);
        assertThat(rejection(sessions.verify(grant.accessToken()))).isEqualTo(SessionRejection.ENDED);
    }

    @Test
    void verificationTellsExpiredFromEndedFromInvalid() {
        SessionGrant grant = startSession();
        assertThat(rejection(sessions.verify(null))).isEqualTo(SessionRejection.INVALID);
        assertThat(rejection(sessions.verify("abc"))).isEqualTo(SessionRejection.INVALID);

        clock.advance(Duration.ofMinutes(5));
        assertThat(rejection(sessions.verify(grant.accessToken()))).isEqualTo(SessionRejection.EXPIRED);

        sessions.end(grant.refreshToken());
        // An ended session wins over expiry: the client must sign in again, not refresh.
        assertThat(rejection(sessions.verify(grant.accessToken()))).isEqualTo(SessionRejection.ENDED);
    }

    /**
     * Two refreshes with one token (two tabs at once): the row lock serialises them, the second sees a used
     * token and ends the session. Pins today's behaviour while the PHS-03 open question stands.
     */
    @Test
    void concurrentRefreshWithOneTokenEndsTheSession() throws Exception {
        SessionGrant grant = startSession();
        CountDownLatch go = new CountDownLatch(1);
        Callable<Sessions.Result<SessionGrant>> refresh = () -> {
            go.await();
            return sessions.refresh(grant.refreshToken());
        };
        List<Sessions.Result<SessionGrant>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<Sessions.Result<SessionGrant>> a = pool.submit(refresh);
            Future<Sessions.Result<SessionGrant>> b = pool.submit(refresh);
            go.countDown();
            results.add(a.get());
            results.add(b.get());
        }

        assertThat(results).filteredOn(r -> r instanceof Sessions.Result.Accepted).hasSize(1);
        assertThat(results).filteredOn(r -> r instanceof Sessions.Result.Rejected<?> rej
                && rej.reason() == SessionRejection.ENDED).hasSize(1);
        SessionGrant winner = results.stream().filter(r -> r instanceof Sessions.Result.Accepted)
                .map(r -> ((Sessions.Result.Accepted<SessionGrant>) r).value()).findFirst().orElseThrow();
        assertThat(rejection(sessions.verify(winner.accessToken()))).isEqualTo(SessionRejection.ENDED);
    }
}
