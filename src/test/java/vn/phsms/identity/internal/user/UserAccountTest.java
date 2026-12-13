package vn.phsms.identity.internal.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import vn.phsms.identity.internal.user.UserAccount.Contact;
import vn.phsms.identity.internal.user.UserAccount.Profile;
import vn.phsms.identity.internal.user.UserAccount.Status;

/** State and transitions of one User (FR-AUTH-001..003, BR-DAT-012, Q09). */
class UserAccountTest {

    private static final Instant T0 = Instant.parse("2026-12-12T08:00:00Z");
    private static final Profile PROFILE = new Profile("An", "vi-VN", "PN-1");

    private static UserAccount registered() {
        return UserAccount.register(UUID.randomUUID(), PROFILE, "hash-1", UUID.randomUUID(), "+84901234567",
                UUID.randomUUID(), "an@example.com", T0);
    }

    @Test
    void registrationStartsPendingWithAnUnverifiedPrimaryPhone() {
        UserAccount account = registered();

        assertThat(account.status()).isEqualTo(Status.PENDING_VERIFICATION);
        assertThat(account.phone()).get().satisfies(phone -> {
            assertThat(phone.primary()).isTrue();
            assertThat(phone.verifiedAt()).isNull();
        });
        assertThat(account.contacts()).extracting(Contact::type).containsExactly("PHONE", "EMAIL");
    }

    @Test
    void retakingAPendingRegistrationReplacesProfileAndPasswordAndDropsUnverifiedEmails() {
        UserAccount account = registered();
        Instant later = T0.plusSeconds(60);

        account.retakeRegistration(new Profile("Binh", "en-US", "PN-2"), "hash-2", UUID.randomUUID(), "b@example.com",
                later);

        assertThat(account.profile()).isEqualTo(new Profile("Binh", "en-US", "PN-2"));
        assertThat(account.passwordHash()).isEqualTo("hash-2");
        assertThat(account.passwordChangedAt()).isEqualTo(later);
        assertThat(account.contacts()).filteredOn(c -> c.type().equals("EMAIL") && c.active())
                .extracting(Contact::value).containsExactly("b@example.com");
    }

    @Test
    void onlyAPendingRegistrationCanBeRetaken() {
        UserAccount account = registered();
        account.verifyContact(account.phone().orElseThrow().id(), T0);

        assertThatThrownBy(() -> account.retakeRegistration(PROFILE, "hash-2", null, null, T0))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void verifyingAContactActivatesAPendingUser() {
        UserAccount account = registered();
        UUID phoneId = account.phone().orElseThrow().id();

        account.verifyContact(phoneId, T0.plusSeconds(5));

        assertThat(account.status()).isEqualTo(Status.ACTIVE);
        assertThat(account.verifiedPhone()).contains("+84901234567");
    }

    @Test
    void theFifthFailureLocksForOneMinuteAndNamesThePhoneToNotify() {
        UserAccount account = activeAccount();

        for (int i = 0; i < 4; i++) {
            assertThat(account.recordFailedSignIn(T0)).isEmpty();
        }
        Optional<NewLock> lock = account.recordFailedSignIn(T0);

        assertThat(lock).contains(new NewLock(Duration.ofMinutes(1), "+84901234567"));
        assertThat(account.lockRemaining(T0.plusSeconds(30))).contains(Duration.ofSeconds(30));
        assertThat(account.lockRemaining(T0.plusSeconds(60))).isEmpty();
    }

    @Test
    void aRelockDoublesAndDoesNotNotifyAgain() {
        UserAccount account = activeAccount();
        for (int i = 0; i < 5; i++) {
            account.recordFailedSignIn(T0);
        }

        Optional<NewLock> relock = account.recordFailedSignIn(T0.plusSeconds(61));

        assertThat(relock).contains(new NewLock(Duration.ofMinutes(2), null));
    }

    @Test
    void aSuccessfulSignInClearsTheFailuresAndTheLock() {
        UserAccount account = activeAccount();
        for (int i = 0; i < 5; i++) {
            account.recordFailedSignIn(T0);
        }

        account.recordSuccessfulSignIn();

        assertThat(account.failedSignIns()).isZero();
        assertThat(account.lockRemaining(T0)).isEmpty();
    }

    @Test
    void rehashingKeepsTheTimeThePasswordWasChosen() {
        UserAccount account = activeAccount();

        account.rehashPassword("hash-new");

        assertThat(account.passwordHash()).isEqualTo("hash-new");
        assertThat(account.passwordChangedAt()).isEqualTo(T0);
    }

    private static UserAccount activeAccount() {
        UserAccount account = registered();
        account.verifyContact(account.phone().orElseThrow().id(), T0);
        return account;
    }
}
