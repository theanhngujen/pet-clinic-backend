package vn.phsms.auth.service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.auth.entity.App;
import vn.phsms.auth.entity.RefreshToken;
import vn.phsms.auth.entity.SignIn;
import vn.phsms.auth.repository.RefreshTokenRepository;
import vn.phsms.auth.repository.SignInRepository;
import vn.phsms.shared.DomainException;
import vn.phsms.shared.Pepper;
import vn.phsms.staff.ActiveStaffMember;
import vn.phsms.staff.StaffFacade;

/** The Sign-Ins and the refresh tokens that keep them alive (ADR 0006). */
@Service
class SignInService {

    private static final Logger log = LoggerFactory.getLogger(SignInService.class);
    private static final int TOKEN_BYTES = 32;

    private final SignInRepository signIns;
    private final RefreshTokenRepository refreshTokens;
    private final StaffFacade staff;
    private final Pepper pepper;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    SignInService(
            SignInRepository signIns,
            RefreshTokenRepository refreshTokens,
            StaffFacade staff,
            Pepper pepper,
            Clock clock) {
        this.signIns = signIns;
        this.refreshTokens = refreshTokens;
        this.staff = staff;
        this.pepper = pepper;
        this.clock = clock;
    }

    /** Starts a Sign-In of this Customer Account in the mobile app and returns its first refresh token. */
    @Transactional
    public String startForCustomer(UUID customerAccountId) {
        return start(App.MOBILE, customerAccountId, clock.instant());
    }

    /**
     * Starts a Sign-In of this staff member in the web app and returns its first refresh token, or returns empty when
     * they changed since their password was checked. {@code startedAt} is a time before that check.
     *
     * <p>Checking a password is slow, so an Admin may reset it or deactivate the staff member meanwhile. Their Sign-Ins
     * are revoked once, right after that, and one saved later would stay alive. So the staff member is held unchanged
     * while it is saved: the change came first and is seen here, or it waits and its revocation finds the Sign-In.
     */
    @Transactional
    public Optional<String> startForStaffMember(ActiveStaffMember staffMember, Instant startedAt) {
        if (!staff.holdUnchanged(staffMember)) {
            return Optional.empty();
        }
        return Optional.of(start(App.WEB, staffMember.id(), startedAt));
    }

    private String start(App app, UUID personId, Instant startedAt) {
        return issueTokenOf(signIns.save(SignIn.start(app, personId, startedAt)));
    }

    /**
     * Exchanges a refresh token of this app for the next one, or returns empty when there is none or it does not work.
     * A spent one that is used again too late revokes every Sign-In of its person. That has to be committed, so this
     * throws nothing and its callers refuse the request outside the transaction. Requests that use the same token at
     * once need no lock: whichever records its first use last, the others came within the grace period.
     */
    @Transactional
    public Optional<Refreshed> refresh(App app, @Nullable String refreshToken) {
        if (refreshToken == null) {
            return Optional.empty();
        }
        var token = refreshTokens.findByTokenHash(pepper.hash(refreshToken)).orElse(null);
        if (token == null) {
            return Optional.empty();
        }
        var signIn = signIns.findById(token.signInId()).orElseThrow();
        // The token of a revoked Sign-In may be a stolen copy: it must not end the Sign-In its owner started since.
        if (signIn.app() != app || signIn.revoked()) {
            return Optional.empty();
        }
        return switch (token.use(clock.instant())) {
            case ACCEPTED -> Optional.of(new Refreshed(signIn.personId(), issueTokenOf(signIn)));
            case EXPIRED -> Optional.empty();
            case REUSED -> {
                var revoked = signIns.revokeAllOf(signIn.personId(), clock.instant());
                log.warn(
                        "A spent refresh token of Sign-In {} was used again. Revoked all {} Sign-Ins of {}",
                        signIn.id(),
                        revoked,
                        signIn.personId());
                yield Optional.empty();
            }
        };
    }

    /**
     * Ends the Sign-In of this refresh token of this app, also when the token is spent or expired. Does nothing when
     * there is no token or it is unknown. A refresh at the same time needs no lock: the token it hands out belongs to
     * the same Sign-In.
     */
    @Transactional
    public void signOut(App app, @Nullable String refreshToken) {
        if (refreshToken == null) {
            return;
        }
        refreshTokens
                .findByTokenHash(pepper.hash(refreshToken))
                .map(token -> signIns.findById(token.signInId()).orElseThrow())
                .filter(signIn -> signIn.app() == app)
                .ifPresent(signIn -> {
                    signIn.revoke(clock.instant());
                    log.info("{} signed out of Sign-In {}", signIn.personId(), signIn.id());
                });
    }

    /** Revokes every Sign-In of this staff member that began before {@code end}. */
    @Transactional
    public void revokeStartedBefore(UUID staffMemberId, Instant end) {
        var revoked = signIns.revokeAllOfStartedBefore(staffMemberId, end, clock.instant());
        log.info("Revoked {} Sign-Ins of staff member {} that began before {}", revoked, staffMemberId, end);
    }

    /** Revokes every Sign-In of this staff member. */
    @Transactional
    public void revokeAll(UUID staffMemberId) {
        var revoked = signIns.revokeAllOf(staffMemberId, clock.instant());
        log.info("Revoked {} Sign-Ins of staff member {}", revoked, staffMemberId);
    }

    /** Revokes every Sign-In of this Customer Account. */
    @Transactional
    public void revokeAllOfCustomerAccount(UUID customerAccountId) {
        var revoked = signIns.revokeAllOf(customerAccountId, clock.instant());
        log.info("Revoked {} Sign-Ins of Customer Account {}", revoked, customerAccountId);
    }

    /** The one answer to a refresh token that does not work, whatever the reason. */
    static DomainException invalidRefreshToken() {
        return new DomainException(
                "invalid-refresh-token", HttpStatus.UNAUTHORIZED, "The refresh token does not work; sign in again");
    }

    private String issueTokenOf(SignIn signIn) {
        var bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        var token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokens.save(RefreshToken.issue(signIn.id(), pepper.hash(token), clock.instant()));
        return token;
    }

    /** Whose Sign-In was refreshed, and its next refresh token. */
    record Refreshed(UUID personId, String refreshToken) {}
}
