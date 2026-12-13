package vn.phsms.identity.internal.session;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import vn.phsms.audit.AuditWriter;
import vn.phsms.audit.AuditWriter.AuditEntry;
import vn.phsms.identity.internal.session.AuthSession.Refresh;
import vn.phsms.identity.internal.session.AuthSessions.Presented;
import vn.phsms.shared.Ids;

/**
 * The Session module's use cases (SDS 06 §2.2–2.3): starts, refreshes, ends and verifies sessions. Each loads an
 * {@link AuthSession}, invokes its transition and saves it (Q09). Callers get a {@link SessionGrant} or a
 * {@link SessionRejection}; tokens, lifetimes and storage stay inside.
 */
@Component
public class Sessions {

    private static final String AUTH_SESSION = "AUTH_SESSION";

    /** The outcome of a refresh or a verification. */
    public sealed interface Result<T> {
        record Accepted<T>(T value) implements Result<T> {
        }

        record Rejected<T>(SessionRejection reason) implements Result<T> {
        }
    }

    private final AuthSessions sessions;
    private final Clock clock;
    private final SessionLifetimes lifetimes;
    private final AccessTokens accessTokens;
    private final AuditWriter audit;

    Sessions(AuthSessions sessions, Clock clock, SessionLifetimes lifetimes, AccessTokens accessTokens,
             AuditWriter audit) {
        this.sessions = sessions;
        this.clock = clock;
        this.lifetimes = lifetimes;
        this.accessTokens = accessTokens;
        this.audit = audit;
    }

    /**
     * Starts an OWNER session after a password sign-in (staff contexts come from a context switch, PHS-05).
     * Runs in the caller's transaction, so the session commits with the sign-in that created it.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public SessionGrant start(UUID userId, ClientDetails client) {
        Instant now = clock.instant();
        ContextType context = ContextType.OWNER;
        AuthSession session = AuthSession.start(Ids.newId(clock), userId, context, List.of("pwd"), now,
                lifetimes.idle(context), lifetimes.absolute(context));
        sessions.insert(session, client);
        return grant(session, now);
    }

    /**
     * Rotates a refresh token (SDS 06 §2.3). A token that was already used means a copy is in other hands: the
     * session is ended and the event audited (TC-SEC-056). Rejections return normally so that the revocation commits.
     */
    @Transactional
    public Result<SessionGrant> refresh(String refreshToken) {
        Instant now = clock.instant();
        Optional<Presented> found = find(refreshToken);
        if (found.isEmpty()) {
            return rejected(SessionRejection.INVALID);
        }
        Presented p = found.get();
        AuthSession session = p.session();
        Refresh outcome = session.refresh(p.used(), now, lifetimes.idle(session.contextType()));
        return switch (outcome) {
            case REUSE_DETECTED -> {
                sessions.save(session);
                audit.record(AuditEntry.failure(session.userId(), "REFRESH_TOKEN_REUSED", AUTH_SESSION, session.id(),
                        "SESSION_REVOKED", null));
                yield rejected(SessionRejection.ENDED);
            }
            case ENDED -> rejected(SessionRejection.ENDED);
            case ROTATED -> {
                sessions.markRefreshTokenUsed(p.tokenId(), now);
                sessions.save(session);
                yield new Result.Accepted<>(grant(session, now));
            }
        };
    }

    /** FR-AUTH-007: logout ends the session the token belongs to, whatever state that token is in. */
    @Transactional
    public void end(String refreshToken) {
        find(refreshToken).map(Presented::session).filter(s -> s.end(clock.instant())).ifPresent(s -> {
            sessions.save(s);
            audit.record(AuditEntry.success(s.userId(), "LOGOUT", AUTH_SESSION, s.id(), null));
        });
    }

    /**
     * Checks an access token on every authenticated request (Q49: revocation is seen by the next request after
     * commit). An ended session wins over expiry: the client must sign in again, not refresh.
     */
    public Result<VerifiedSession> verify(String accessToken) {
        Optional<AccessTokens.Genuine> genuine = accessTokens.read(accessToken);
        if (genuine.isEmpty()) {
            return rejected(SessionRejection.INVALID);
        }
        Instant now = clock.instant();
        if (!sessions.isActive(genuine.get().session().sessionId(), now)) {
            return rejected(SessionRejection.ENDED);
        }
        if (!now.isBefore(genuine.get().expiresAt())) {
            return rejected(SessionRejection.EXPIRED);
        }
        return new Result.Accepted<>(genuine.get().session());
    }

    private Optional<Presented> find(String refreshToken) {
        return refreshToken == null ? Optional.empty()
                : sessions.findByRefreshTokenHash(RefreshTokens.hash(refreshToken));
    }

    /** New access token and a new refresh token of the session's family, valid until the idle limit. */
    private SessionGrant grant(AuthSession session, Instant now) {
        String access = accessTokens.issue(session.id(), session.userId(), session.contextType(), session.amr(),
                session.authTime(), now);
        String refresh = RefreshTokens.newToken();
        sessions.insertRefreshToken(Ids.newId(clock), session.id(), RefreshTokens.hash(refresh), now,
                session.idleExpiresAt());
        return new SessionGrant(access, now.plus(AccessTokens.TTL), refresh, session.idleExpiresAt(),
                session.contextType());
    }

    private static <T> Result<T> rejected(SessionRejection reason) {
        return new Result.Rejected<>(reason);
    }
}
