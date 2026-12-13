package vn.phsms.identity.internal.signin;

import java.time.Duration;
import java.util.Map;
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
import vn.phsms.identity.internal.user.Authentication;
import vn.phsms.identity.internal.user.NewLock;
import vn.phsms.identity.internal.user.Refusal;
import vn.phsms.identity.internal.user.Users;
import vn.phsms.messaging.MessageChannelPort;
import vn.phsms.messaging.OutboundMessage;

/** FR-AUTH-003 sign in with credentials and progressive lockout (SDS 06 §2.1, §2.3, THR-12). */
@Service
public class SignInService {

    private static final String USER_ACCOUNT = "USER_ACCOUNT";

    private final Users users;
    private final Sessions sessions;
    private final SecretHasher hasher;
    private final AuditWriter audit;
    private final MessageChannelPort messages;

    SignInService(Users users, Sessions sessions, SecretHasher hasher, AuditWriter audit, MessageChannelPort messages) {
        this.users = users;
        this.sessions = sessions;
        this.hasher = hasher;
        this.audit = audit;
        this.messages = messages;
    }

    /** One sign-in attempt (SDS 05 §2 command object). */
    public record LoginAttempt(String identifier, String password, String ip, String userAgent) {
    }

    public sealed interface Result {
        record SignedIn(SessionGrant grant) implements Result {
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
        return switch (users.authenticate(attempt.identifier(), attempt.password())) {
            case Authentication.Refused r -> refused(r, ipHash);
            case Authentication.Authenticated a -> {
                SessionGrant grant = sessions.start(a.userId(), new ClientDetails(ipHash, attempt.userAgent()));
                audit.record(AuditEntry.success(a.userId(), "LOGIN_SUCCESS", USER_ACCOUNT, a.userId(), ipHash));
                yield new Result.SignedIn(grant);
            }
        };
    }

    private Result refused(Authentication.Refused r, String ipHash) {
        UUID userId = r.userId();
        String reason = r.reason() == Refusal.LOCKED ? "ACCOUNT_LOCKED" : "INVALID_CREDENTIALS";
        audit.record(AuditEntry.failure(userId, "LOGIN_FAILED", USER_ACCOUNT, userId, reason, ipHash));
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
