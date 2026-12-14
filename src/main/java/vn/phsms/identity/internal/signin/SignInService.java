package vn.phsms.identity.internal.signin;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.phsms.audit.AuditWriter.AuditEntry;
import vn.phsms.audit.AuditWriter;
import vn.phsms.identity.internal.AfterCommit;
import vn.phsms.identity.internal.SecretHasher;
import vn.phsms.identity.internal.session.ClientDetails;
import vn.phsms.identity.internal.session.SessionGrant;
import vn.phsms.identity.internal.session.Sessions;
import vn.phsms.identity.internal.session.VerifiedSession;
import vn.phsms.identity.internal.twofactor.TwoFactor;
import vn.phsms.identity.internal.user.Authentication;
import vn.phsms.identity.internal.user.NewLock;
import vn.phsms.identity.internal.user.Refusal;
import vn.phsms.identity.internal.user.Users;
import vn.phsms.messaging.MessageChannelPort;
import vn.phsms.messaging.OutboundMessage;

/**
 * FR-AUTH-003 sign in with credentials and progressive lockout, FR-AUTH-006 the second factor at sign-in, and the
 * BR-SEC-010 step-up (SDS 06 §2.1, §2.3, THR-12).
 */
@Service
public class SignInService {

    private static final String USER_ACCOUNT = "USER_ACCOUNT";
    private static final String AUTH_SESSION = "AUTH_SESSION";
    /** Offered at the second step; SMS or email codes wait for the organization 2FA policy. */
    public static final List<TwoFactor.Method> SECOND_FACTOR_METHODS =
            List.of(TwoFactor.Method.TOTP, TwoFactor.Method.RECOVERY_CODE);
    private static final List<String> TWO_FACTOR_AMR = List.of(Sessions.PASSWORD, Sessions.ONE_TIME_PASSWORD);

    private final Users users;
    private final Sessions sessions;
    private final TwoFactor twoFactor;
    private final LoginChallenges challenges;
    private final SecretHasher hasher;
    private final AuditWriter audit;
    private final MessageChannelPort messages;
    private final Clock clock;

    SignInService(Users users, Sessions sessions, TwoFactor twoFactor, LoginChallenges challenges, SecretHasher hasher,
                  AuditWriter audit, MessageChannelPort messages, Clock clock) {
        this.users = users;
        this.sessions = sessions;
        this.twoFactor = twoFactor;
        this.challenges = challenges;
        this.hasher = hasher;
        this.audit = audit;
        this.messages = messages;
        this.clock = clock;
    }

    /** One sign-in attempt (SDS 05 §2 command object). */
    public record LoginAttempt(String identifier, String password, String ip, String userAgent) {
    }

    /** The second step of a sign-in with 2FA (SDS 06 §2.3). */
    public record SecondFactorAttempt(UUID challengeId, TwoFactor.Method method, String code, String ip,
                                      String userAgent) {
    }

    public sealed interface Result {
        record SignedIn(SessionGrant grant) implements Result {
        }

        /** The password was right; the second factor is still needed (202, TC-API-041). */
        record SecondFactorRequired(UUID challengeId, List<TwoFactor.Method> methods) implements Result {
        }

        record InvalidCredentials() implements Result {
        }

        record Locked(Duration retryAfter) implements Result {
        }
    }

    /** Failures return normally so the failure count and their audit events commit. */
    @Transactional
    public Result login(LoginAttempt attempt) {
        String ipHash = hasher.ipHash(attempt.ip());
        return switch (users.authenticate(attempt.identifier(), attempt.password(), twoFactor::isEnrolled)) {
            case Authentication.Refused r -> refused(r, "LOGIN_FAILED", ipHash);
            case Authentication.Authenticated a when twoFactor.isEnrolled(a.userId()) -> {
                UUID challengeId = challenges.create(a.userId(), ipHash, clock.instant());
                audit.record(AuditEntry.success(a.userId(), "LOGIN_SECOND_FACTOR_REQUIRED", USER_ACCOUNT, a.userId(),
                        ipHash));
                yield new Result.SecondFactorRequired(challengeId, SECOND_FACTOR_METHODS);
            }
            case Authentication.Authenticated a -> {
                SessionGrant grant = sessions.start(a.userId(), new ClientDetails(ipHash, attempt.userAgent()));
                audit.record(AuditEntry.success(a.userId(), "LOGIN_SUCCESS", USER_ACCOUNT, a.userId(), ipHash));
                yield new Result.SignedIn(grant);
            }
        };
    }

    /**
     * FR-AUTH-006: completes a sign-in whose password was right with a TOTP or recovery code. A wrong code costs
     * one of the challenge's 5 attempts and counts towards the account lockout, across new sign-ins too; an unknown,
     * used or expired challenge needs a new sign-in. A user closed or locked since the password step is refused.
     * Failures return normally so the attempt, the failure count and their audit events commit.
     */
    @Transactional
    public Result completeSecondFactor(SecondFactorAttempt attempt) {
        Instant now = clock.instant();
        String ipHash = hasher.ipHash(attempt.ip());
        Optional<UUID> user = challenges.attempt(attempt.challengeId(), now);
        if (user.isEmpty()) {
            return new Result.InvalidCredentials();
        }
        UUID userId = user.get();
        return switch (users.completeSecondStep(userId,
                () -> twoFactor.verify(userId, attempt.method(), attempt.code()))) {
            case Authentication.Refused r -> refused(r, "LOGIN_FAILED", ipHash);
            case Authentication.Authenticated a -> {
                challenges.consume(attempt.challengeId(), now);
                SessionGrant grant = sessions.start(userId, new ClientDetails(ipHash, attempt.userAgent()),
                        TWO_FACTOR_AMR);
                audit.record(AuditEntry.success(userId, "LOGIN_SUCCESS", USER_ACCOUNT, userId, ipHash));
                yield new Result.SignedIn(grant);
            }
        };
    }

    /** A step-up (BR-SEC-010): password and second factor again, in the caller's session. */
    public record StepUpAttempt(VerifiedSession session, String password, TwoFactor.Method method, String code,
                                String ip) {
    }

    public sealed interface StepUpResult {
        record SteppedUp(Sessions.StepUpGrant grant) implements StepUpResult {
        }

        /** No second factor is enrolled, so a step-up is not possible (TWO_FACTOR_ENROLMENT_REQUIRED). */
        record EnrolmentRequired() implements StepUpResult {
        }

        record InvalidCredentials() implements StepUpResult {
        }

        record Locked(Duration retryAfter) implements StepUpResult {
        }

        /** The session ended between the request's verification and the step-up. */
        record SessionEnded() implements StepUpResult {
        }
    }

    /**
     * Re-authenticates the session's user. A wrong password or second factor counts towards the sign-in lockout
     * (SDS 06 §9 limits step-up like sign-in). Failures return normally so the failure count and their audit events
     * commit.
     */
    @Transactional
    public StepUpResult stepUp(StepUpAttempt attempt) {
        UUID userId = attempt.session().userId();
        String ipHash = hasher.ipHash(attempt.ip());
        if (attempt.method() == null || !twoFactor.isEnrolled(userId)) {
            return new StepUpResult.EnrolmentRequired();
        }
        Authentication outcome = users.reauthenticate(userId, attempt.password(), true);
        if (outcome instanceof Authentication.Authenticated) {
            outcome = users.completeSecondStep(userId, () -> twoFactor.verify(userId, attempt.method(), attempt.code()));
        }
        return switch (outcome) {
            case Authentication.Refused r -> switch (refused(r, "STEP_UP_FAILED", ipHash)) {
                case Result.Locked l -> new StepUpResult.Locked(l.retryAfter());
                default -> new StepUpResult.InvalidCredentials();
            };
            case Authentication.Authenticated a -> sessions.stepUp(attempt.session().sessionId())
                    .<StepUpResult>map(grant -> {
                        audit.record(AuditEntry.success(userId, "STEP_UP", AUTH_SESSION, attempt.session().sessionId(),
                                ipHash));
                        return new StepUpResult.SteppedUp(grant);
                    })
                    .orElseGet(StepUpResult.SessionEnded::new);
        };
    }

    public sealed interface EnrolmentResult {
        record Started(TwoFactor.Enrolment enrolment) implements EnrolmentResult {
        }

        record InvalidCredentials() implements EnrolmentResult {
        }

        record Locked(Duration retryAfter) implements EnrolmentResult {
        }
    }

    /**
     * FR-AUTH-006, THR-12: starts TOTP enrolment after the password is given again, so an access token alone cannot
     * put a second factor on the account and lock its owner out. A wrong password counts towards the sign-in lockout.
     * Failures return normally so the failure count and their audit events commit; an enrolled user gets
     * {@code INVALID_STATE_TRANSITION} from {@link TwoFactor#enrol}.
     */
    @Transactional
    public EnrolmentResult startTotpEnrolment(UUID userId, String password, String ip) {
        String ipHash = hasher.ipHash(ip);
        return switch (users.reauthenticate(userId, password, false)) {
            case Authentication.Refused r -> switch (refused(r, "TWO_FACTOR_ENROLMENT_FAILED", ipHash)) {
                case Result.Locked l -> new EnrolmentResult.Locked(l.retryAfter());
                default -> new EnrolmentResult.InvalidCredentials();
            };
            case Authentication.Authenticated a -> new EnrolmentResult.Started(twoFactor.enrol(userId));
        };
    }

    private Result refused(Authentication.Refused r, String action, String ipHash) {
        UUID userId = r.userId();
        String reason = switch (r.reason()) {
            case LOCKED -> "ACCOUNT_LOCKED";
            case INVALID_CREDENTIALS -> "INVALID_CREDENTIALS";
            case SECOND_FACTOR_INVALID -> "SECOND_FACTOR_INVALID";
        };
        audit.record(AuditEntry.failure(userId, action, USER_ACCOUNT, userId, reason, ipHash));
        NewLock lock = r.newLock();
        if (lock != null) {
            audit.record(AuditEntry.success(userId, "ACCOUNT_LOCKED", USER_ACCOUNT, userId, ipHash));
            if (lock.notifyPhone() != null) {
                notifyLocked(userId, lock);
            }
        }
        return r.reason() == Refusal.LOCKED ? new Result.Locked(r.retryAfter()) : new Result.InvalidCredentials();
    }

    /** FR-AUTH-003 AC2: the owner learns of the lock on the verified phone, after commit. */
    private void notifyLocked(UUID userId, NewLock lock) {
        var message = new OutboundMessage(OutboundMessage.Channel.SMS, lock.notifyPhone(), "ACCOUNT_LOCKED",
                Map.of("minutes", String.valueOf(lock.duration().toMinutes())));
        AfterCommit.run("send lock notice to user " + userId, () -> messages.send(message));
    }
}
