package vn.phsms.identity.internal.recovery;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.phsms.audit.AuditWriter;
import vn.phsms.audit.AuditWriter.AuditEntry;
import vn.phsms.identity.internal.AfterCommit;
import vn.phsms.identity.internal.otp.OtpChallenges;
import vn.phsms.identity.internal.otp.OtpChallenges.Purpose;
import vn.phsms.identity.internal.session.Sessions;
import vn.phsms.identity.internal.signin.LoginChallenges;
import vn.phsms.identity.internal.twofactor.TwoFactor;
import vn.phsms.identity.internal.user.PasswordReset;
import vn.phsms.identity.internal.user.RecoveryContact;
import vn.phsms.identity.internal.user.Users;
import vn.phsms.messaging.MessageChannelPort;
import vn.phsms.messaging.OutboundMessage;

/**
 * FR-AUTH-005 recover password (SDS 06 §2.1 account recovery): a one-time code to a verified channel, then a new
 * password that ends every session (BR-SEC-006) and removes TOTP. Unknown identifiers get the same answer, the same limits and the
 * same amount of work, with a challenge whose code is never sent (AC2, TC-SEC-058).
 */
@Service
public class PasswordRecoveryService {

    private static final String USER_ACCOUNT = "USER_ACCOUNT";

    private final Users users;
    private final OtpChallenges otp;
    private final Sessions sessions;
    private final LoginChallenges loginChallenges;
    private final TwoFactor twoFactor;
    private final AuditWriter audit;
    private final MessageChannelPort messages;
    private final Clock clock;

    PasswordRecoveryService(Users users, OtpChallenges otp, Sessions sessions, LoginChallenges loginChallenges,
                            TwoFactor twoFactor, AuditWriter audit, MessageChannelPort messages, Clock clock) {
        this.users = users;
        this.otp = otp;
        this.sessions = sessions;
        this.loginChallenges = loginChallenges;
        this.twoFactor = twoFactor;
        this.audit = audit;
        this.messages = messages;
        this.clock = clock;
    }

    /**
     * Sends a reset code to {@code identifier} when it is a verified phone or email of an active user. Send limits
     * apply per identifier and IP whether or not it belongs to an account (429).
     */
    @Transactional
    public OtpChallenges.Issued request(String identifier, String ip) {
        Instant now = clock.instant();
        var destination = otp.destination(identifier.strip(), ip);
        otp.lockAndCheckSendLimits(destination, now);
        Optional<RecoveryContact> contact = users.findRecoveryContact(destination.address());
        if (contact.isEmpty()) {
            return otp.issueDecoy(Purpose.PASSWORD_RESET, destination, now);
        }
        RecoveryContact c = contact.get();
        audit.record(AuditEntry.success(c.userId(), "PASSWORD_RESET_REQUESTED", USER_ACCOUNT, c.userId(),
                destination.ipHash()));
        // The code goes to the address as the user verified it, not as it was typed.
        var verified = new OtpChallenges.Destination(destination.channel(), c.address(), destination.hash(),
                destination.ipHash());
        return otp.issue(Purpose.PASSWORD_RESET, c.userId(), c.contactId(), verified, now);
    }

    public enum Outcome { CHANGED, INVALID, EXPIRED, ATTEMPTS_EXCEEDED }

    /**
     * Sets the new password when the code matches, ends every session of the user, cancels second-factor steps of
     * the old password, removes TOTP and its recovery codes (THR-12: a lost or planted factor must not outlive the
     * reset) and notifies the user, saying whether 2FA was removed. Failures return normally so the counted attempt
     * commits.
     */
    @Transactional
    public Outcome confirm(UUID challengeId, String code, String newPassword, String ip) {
        Instant now = clock.instant();
        String ipHash = otp.ipHash(ip);
        var check = otp.check(Purpose.PASSWORD_RESET, challengeId, code, now);
        Outcome outcome = switch (check.result()) {
            case INVALID -> Outcome.INVALID;
            case EXPIRED -> Outcome.EXPIRED;
            case ATTEMPTS_EXCEEDED -> Outcome.ATTEMPTS_EXCEEDED;
            case MATCHED -> Outcome.CHANGED;
        };
        UUID userId = check.userId();
        if (outcome != Outcome.CHANGED) {
            if (userId != null) {
                audit.record(AuditEntry.failure(userId, "PASSWORD_RESET_FAILED", USER_ACCOUNT, userId, outcome.name(),
                        ipHash));
            }
            return outcome;
        }
        if (!(users.resetPassword(userId, newPassword) instanceof PasswordReset.Changed changed)) {
            audit.record(AuditEntry.failure(userId, "PASSWORD_RESET_FAILED", USER_ACCOUNT, userId, "USER_NOT_ACTIVE",
                    ipHash));
            return Outcome.INVALID;
        }
        int ended = sessions.endAllForPasswordReset(userId);
        loginChallenges.cancelOpen(userId, now);
        boolean twoFactorRemoved = twoFactor.removeForPasswordReset(userId);
        audit.record(AuditEntry.success(userId, "PASSWORD_RESET", USER_ACCOUNT, userId, ipHash));
        if (changed.notifyPhone() != null) {
            var message = new OutboundMessage(OutboundMessage.Channel.SMS, changed.notifyPhone(), "PASSWORD_CHANGED",
                    Map.of("sessionsEnded", String.valueOf(ended), "twoFactorRemoved",
                            String.valueOf(twoFactorRemoved)));
            AfterCommit.run("send password-change notice to user " + userId, () -> messages.send(message));
        }
        return Outcome.CHANGED;
    }
}
