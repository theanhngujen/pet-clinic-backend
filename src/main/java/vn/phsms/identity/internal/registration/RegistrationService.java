package vn.phsms.identity.internal.registration;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.phsms.audit.AuditWriter.AuditEntry;
import vn.phsms.audit.AuditWriter;
import vn.phsms.identity.internal.otp.OtpChallenges;
import vn.phsms.identity.internal.user.ContactVerification;
import vn.phsms.identity.internal.user.NewUser;
import vn.phsms.identity.internal.user.Users;
import vn.phsms.shared.ConflictException;
import vn.phsms.shared.Ids;

/** FR-AUTH-001 register and FR-AUTH-002 contact verification (SDS 06 §2.1). */
@Service
public class RegistrationService {

    private static final String USER_ACCOUNT = "USER_ACCOUNT";

    private final JdbcClient jdbc;
    private final Clock clock;
    private final Users users;
    private final OtpChallenges otp;
    private final AuditWriter audit;

    RegistrationService(JdbcClient jdbc, Clock clock, Users users, OtpChallenges otp, AuditWriter audit) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.users = users;
        this.otp = otp;
        this.audit = audit;
    }

    public record Registration(String displayName, String phone, String email, String password,
                        String privacyNoticeVersion, String locale, String ip) {
    }

    /**
     * Creates the user in {@code PENDING_VERIFICATION} and sends a code to the phone. A phone that is still
     * pending is taken over by the new registration (one pending user per phone; earlier codes stop working).
     */
    @Transactional
    public OtpChallenges.Issued register(Registration r) {
        Instant now = clock.instant();
        var destination = otp.destination(r.phone(), r.ip());
        // Held until commit: serialises registrations of one phone, as Users.register requires.
        otp.lockAndCheckSendLimits(destination, now);
        var outcome = users.register(new NewUser(r.displayName(), r.phone(), r.email(), r.password(),
                r.privacyNoticeVersion(), r.locale()));
        if (!(outcome instanceof vn.phsms.identity.internal.user.Registration.Registered registered)) {
            // Same answer for owner and staff accounts: the body only points to sign-in or recovery (FR-AUTH-001 AC2).
            throw new ConflictException("DUPLICATE");
        }
        UUID userId = registered.userId();
        // FR-AUTH-001 AC3: the accepted privacy-notice version, as an insert-only consent record.
        jdbc.sql("""
                insert into iam.consent_record (id, user_id, type, document_version, granted_at)
                values (?, ?, 'PRIVACY_NOTICE', ?, ?)
                """).params(Ids.newId(clock), userId, r.privacyNoticeVersion(), now.atOffset(ZoneOffset.UTC)).update();
        audit.record(AuditEntry.success(userId, "USER_REGISTERED", USER_ACCOUNT, userId, destination.ipHash()));
        return otp.issue(OtpChallenges.Purpose.VERIFY_CONTACT, userId, registered.phoneContactId(), destination, now);
    }

    public enum Outcome { VERIFIED, INVALID, EXPIRED, ATTEMPTS_EXCEEDED, DUPLICATE }

    /**
     * FR-AUTH-002: checks the code and, when it matches, verifies the contact and activates the user.
     * Failures return normally so the counted attempt and its audit event commit.
     */
    @Transactional
    public Outcome confirm(UUID challengeId, String code, String ip) {
        Instant now = clock.instant();
        String ipHash = otp.ipHash(ip);
        var check = otp.check(OtpChallenges.Purpose.VERIFY_CONTACT, challengeId, code, now);
        Outcome outcome = switch (check.result()) {
            case INVALID -> Outcome.INVALID;
            case EXPIRED -> Outcome.EXPIRED;
            case ATTEMPTS_EXCEEDED -> Outcome.ATTEMPTS_EXCEEDED;
            case MATCHED -> users.verifyContact(check.contactId()) == ContactVerification.VERIFIED
                    ? Outcome.VERIFIED : Outcome.DUPLICATE;
        };
        if (outcome != Outcome.VERIFIED) {
            if (check.userId() != null) {
                audit.record(AuditEntry.failure(check.userId(), "CONTACT_VERIFICATION_FAILED", USER_ACCOUNT,
                        check.userId(), outcome.name(), ipHash));
            }
            return outcome;
        }
        audit.record(AuditEntry.success(check.userId(), "CONTACT_VERIFIED", USER_ACCOUNT, check.userId(), ipHash));
        return Outcome.VERIFIED;
    }
}
