package vn.phsms.identity.internal.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

import vn.phsms.shared.ConflictException;
import vn.phsms.support.ApiIT;
import vn.phsms.support.Fixtures;

/**
 * L2 tests at the User module's interface (STP §3): real PostgreSQL, the test clock, no HTTP. They cover
 * the cases the STD does not name; the L4 tests in {@code identity/*IT} cover the TC rows.
 */
@Tag("FR-AUTH-003")
class UsersIT extends ApiIT {

    private static final String WRONG = "wrong password";

    @Autowired
    private Users users;

    @Autowired
    private TransactionTemplate transactions;

    private Instant start;

    @BeforeEach
    void rememberClock() {
        start = clock.instant();
    }

    @AfterEach
    void rewindClock() {
        clock.set(start);
    }

    private Authentication authenticate(String identifier, String password) {
        return transactions.execute(tx -> users.authenticate(identifier, password));
    }

    private Registration register(String phone, String email, String password) {
        return transactions.execute(tx -> users.register(
                new NewUser("Nguyễn Thị Hồng", phone, email, password, "2026-11", "vi-VN")));
    }

    private ContactVerification verify(UUID contactId) {
        return transactions.execute(tx -> users.verifyContact(contactId));
    }

    private static Authentication.Refused refused(Authentication a) {
        assertThat(a).isInstanceOf(Authentication.Refused.class);
        return (Authentication.Refused) a;
    }

    private static Registration.Registered registered(Registration r) {
        assertThat(r).isInstanceOf(Registration.Registered.class);
        return (Registration.Registered) r;
    }

    private static void ownerSql(String sql, Object... params) throws SQLException {
        try (var c = connectAsOwner(); var st = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                st.setObject(i + 1, params[i]);
            }
            st.execute();
        }
    }

    private static UUID emailContactId(UUID userId) throws SQLException {
        try (var c = connectAsOwner();
             var st = c.prepareStatement("select id from iam.user_contact where user_id = ? and type = 'EMAIL' and active")) {
            st.setObject(1, userId);
            try (var rs = st.executeQuery()) {
                rs.next();
                return rs.getObject(1, UUID.class);
            }
        }
    }

    @Test
    void operationsRequireTheCallersTransaction() {
        assertThatThrownBy(() -> users.authenticate(Fixtures.freshPhone(), WRONG))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void registeringAPendingPhoneAgainTakesItOver() throws SQLException {
        String phone = Fixtures.freshPhone();
        var first = registered(register(phone, "first-" + phone.substring(1) + "@example.test", "first password 1"));

        var second = registered(register(phone, "second-" + phone.substring(1) + "@example.test", "second password 2"));

        assertThat(second).isEqualTo(first);
        try (var c = connectAsOwner(); var st = c.prepareStatement("""
                select value from iam.user_contact where user_id = ? and type = 'EMAIL' and active
                """)) {
            st.setObject(1, first.userId());
            try (var rs = st.executeQuery()) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getString(1)).startsWith("second-");
                assertThat(rs.next()).isFalse();
            }
        }
        assertThat(verify(second.phoneContactId())).isEqualTo(ContactVerification.VERIFIED);
        assertThat(refused(authenticate(phone, "first password 1")).reason()).isEqualTo(Refusal.INVALID_CREDENTIALS);
        assertThat(authenticate(phone, "second password 2")).isEqualTo(new Authentication.Authenticated(first.userId()));
    }

    @Test
    void contactVerifiedByAnotherUserIsHeldElsewhere() throws SQLException {
        String phone = Fixtures.freshPhone();
        var closed = registered(register(phone, null, Fixtures.PASSWORD));
        verify(closed.phoneContactId());
        // A closed user's verified phone may be registered again, but stays held until it is released.
        ownerSql("update iam.user_account set status = 'CLOSED' where id = ?", closed.userId());
        var again = registered(register(phone, null, Fixtures.PASSWORD));

        assertThat(again.userId()).isNotEqualTo(closed.userId());
        assertThat(verify(again.phoneContactId())).isEqualTo(ContactVerification.HELD_ELSEWHERE);
    }

    /**
     * Two users verify the same email at once: both pass the "held elsewhere" check before either commits,
     * so the unique index decides. The loser's transaction is aborted, so it must fail, not return a result.
     */
    @Test
    void concurrentVerificationOfOneContactLetsTheIndexDecide() throws Exception {
        String email = "shared-" + Fixtures.freshPhone().substring(1) + "@example.test";
        UUID a = emailContactId(registered(register(Fixtures.freshPhone(), email, Fixtures.PASSWORD)).userId());
        UUID b = emailContactId(registered(register(Fixtures.freshPhone(), email, Fixtures.PASSWORD)).userId());
        CountDownLatch firstWrote = new CountDownLatch(1);
        CountDownLatch secondWaits = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<ContactVerification> first = pool.submit(() -> transactions.execute(tx -> {
                ContactVerification v = users.verifyContact(a);
                firstWrote.countDown();
                await(secondWaits);
                return v;
            }));
            firstWrote.await(10, TimeUnit.SECONDS);
            Future<ContactVerification> second = pool.submit(() -> verify(b));
            awaitBlockedOnALock();
            secondWaits.countDown();

            assertThat(first.get(10, TimeUnit.SECONDS)).isEqualTo(ContactVerification.VERIFIED);
            assertThatThrownBy(() -> second.get(10, TimeUnit.SECONDS))
                    .hasCauseInstanceOf(ConflictException.class);
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void awaitBlockedOnALock() throws Exception {
        Instant deadline = Instant.now().plusSeconds(10);
        while (Instant.now().isBefore(deadline)) {
            try (var c = connectAsOwner(); var st = c.prepareStatement("select exists (select 1 from pg_locks where not granted)");
                 var rs = st.executeQuery()) {
                rs.next();
                if (rs.getBoolean(1)) {
                    return;
                }
            }
            Thread.sleep(20);
        }
        throw new AssertionError("second verification never waited on the first");
    }

    /** Registers an account with this email and verifies both its phone and the email. */
    private UUID verifiedWithEmail(String email) throws SQLException {
        Registration.Registered r = registered(register(Fixtures.freshPhone(), email, Fixtures.PASSWORD));
        verify(r.phoneContactId());
        assertThat(verify(emailContactId(r.userId()))).isEqualTo(ContactVerification.VERIFIED);
        return r.userId();
    }

    @Test
    @Tag("FR-AUTH-005")
    void aVerifiedEmailSignsInAndRecoversInAnyCase() throws SQLException {
        String stored = "Mixed.Case-" + Fixtures.freshPhone().substring(1) + "@Example.test";
        UUID userId = verifiedWithEmail(stored);
        String typed = stored.toLowerCase(java.util.Locale.ROOT);

        assertThat(authenticate(typed, Fixtures.PASSWORD)).isEqualTo(new Authentication.Authenticated(userId));
        var contact = transactions.execute(tx -> users.findRecoveryContact(typed)).orElseThrow();
        assertThat(contact.userId()).isEqualTo(userId);
        assertThat(contact.address()).isEqualTo(stored);
    }

    @Test
    @Tag("BR-DAT-012")
    void anEmailVerifiedInAnotherCaseIsHeldElsewhere() throws SQLException {
        String email = "case-" + Fixtures.freshPhone().substring(1) + "@example.test";
        verifiedWithEmail(email.toUpperCase(java.util.Locale.ROOT));
        Registration.Registered other = registered(register(Fixtures.freshPhone(), email, Fixtures.PASSWORD));
        verify(other.phoneContactId());

        assertThat(verify(emailContactId(other.userId()))).isEqualTo(ContactVerification.HELD_ELSEWHERE);
    }

    @Test
    void onlyTheFirstLockOfAStreakCarriesThePhoneToNotify() {
        String phone = activeAccount();
        for (int i = 1; i < 5; i++) {
            assertThat(refused(authenticate(phone, WRONG)).newLock()).isNull();
        }

        var fifth = refused(authenticate(phone, WRONG));
        assertThat(fifth.reason()).isEqualTo(Refusal.INVALID_CREDENTIALS);
        assertThat(fifth.newLock()).isEqualTo(new NewLock(Duration.ofMinutes(1), phone));

        var duringLock = refused(authenticate(phone, Fixtures.PASSWORD));
        assertThat(duringLock.reason()).isEqualTo(Refusal.LOCKED);
        assertThat(duringLock.retryAfter()).isEqualTo(Duration.ofMinutes(1));
        assertThat(duringLock.newLock()).isNull();

        clock.advance(Duration.ofMinutes(1));
        assertThat(refused(authenticate(phone, WRONG)).newLock()).isEqualTo(new NewLock(Duration.ofMinutes(2), null));
    }

    @Test
    void unknownIdentifierIsRefusedAndLockedLikeAKnownOne() {
        String known = activeAccount();
        String unknown = Fixtures.freshPhone();
        for (int i = 0; i < 5; i++) {
            var k = refused(authenticate(known, WRONG));
            var u = refused(authenticate(unknown, WRONG));
            assertThat(u.reason()).isEqualTo(k.reason());
            assertThat(u.userId()).isNull();
            assertThat(u.newLock()).isNull();
        }

        var k = refused(authenticate(known, WRONG));
        var u = refused(authenticate(unknown, WRONG));
        assertThat(u.reason()).isEqualTo(Refusal.LOCKED).isEqualTo(k.reason());
        assertThat(u.retryAfter()).isEqualTo(k.retryAfter()).isEqualTo(Duration.ofMinutes(1));
    }

    @Test
    void successfulSignInClearsTheFailureCount() {
        String phone = activeAccount();
        for (int i = 0; i < 4; i++) {
            authenticate(phone, WRONG);
        }
        assertThat(authenticate(phone, Fixtures.PASSWORD)).isInstanceOf(Authentication.Authenticated.class);

        for (int i = 0; i < 4; i++) {
            assertThat(refused(authenticate(phone, WRONG)).newLock()).isNull();
        }
        assertThat(authenticate(phone, Fixtures.PASSWORD)).isInstanceOf(Authentication.Authenticated.class);
    }
}
