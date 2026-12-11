package vn.phsms.identity.internal.session;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import vn.phsms.audit.AuditWriter;
import vn.phsms.audit.AuditWriter.AuditEntry;
import vn.phsms.shared.Ids;

/**
 * The Session module (SDS 06 §2.2–2.3): starts, refreshes, ends and verifies sessions. A session has one
 * active context and is its refresh-token family: reuse of any used refresh token ends it. Callers get a
 * {@link SessionGrant} or a {@link SessionRejection}; tokens, lifetimes and storage stay inside.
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

    private final JdbcClient jdbc;
    private final Clock clock;
    private final SessionLifetimes lifetimes;
    private final AccessTokens accessTokens;
    private final AuditWriter audit;

    Sessions(JdbcClient jdbc, Clock clock, SessionLifetimes lifetimes, AccessTokens accessTokens, AuditWriter audit) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.lifetimes = lifetimes;
        this.accessTokens = accessTokens;
        this.audit = audit;
    }

    private record Session(UUID id, UUID userId, ContextType contextType, List<String> amr, Instant authTime) {
    }

    /**
     * Starts an OWNER session after a password sign-in (staff contexts come from a context switch, PHS-05).
     * Runs in the caller's transaction, so the session commits with the sign-in that created it.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public SessionGrant start(UUID userId, ClientDetails client) {
        Instant now = clock.instant();
        ContextType context = ContextType.OWNER;
        UUID id = Ids.newId(clock);
        Instant absolute = now.plus(lifetimes.absolute(context));
        Instant idle = min(now.plus(lifetimes.idle(context)), absolute);
        List<String> amr = List.of("pwd");
        jdbc.sql("""
                insert into iam.auth_session (id, user_id, context_type, amr, idle_expires_at, absolute_expires_at,
                                              user_agent, ip_hash, created_at)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """).params(id, userId, context.name(), amr.toArray(String[]::new), ts(idle), ts(absolute),
                        truncate(client.userAgent()), client.ipHash(), ts(now)).update();
        return grant(new Session(id, userId, context, amr, now), idle, now);
    }

    private record Presented(UUID tokenId, boolean used, Session session, boolean revoked, Instant idleExpiresAt,
                             Instant absoluteExpiresAt) {
    }

    /**
     * Rotates a refresh token (SDS 06 §2.3). A token that was already used means a copy is in other hands:
     * the session is ended and the event audited (TC-SEC-056). Rejections return normally so that the
     * revocation commits.
     */
    @Transactional
    public Result<SessionGrant> refresh(String refreshToken) {
        Instant now = clock.instant();
        Optional<Presented> found = find(refreshToken);
        if (found.isEmpty()) {
            return rejected(SessionRejection.INVALID);
        }
        Presented p = found.get();
        if (p.used()) {
            if (!p.revoked()) {
                revoke(p.session(), "REFRESH_TOKEN_REUSE", now);
                audit.record(AuditEntry.failure(p.session().userId(), "REFRESH_TOKEN_REUSED", AUTH_SESSION,
                        p.session().id(), "SESSION_REVOKED", null));
            }
            return rejected(SessionRejection.ENDED);
        }
        if (p.revoked() || !now.isBefore(p.idleExpiresAt()) || !now.isBefore(p.absoluteExpiresAt())) {
            return rejected(SessionRejection.ENDED);
        }
        jdbc.sql("update iam.refresh_token set used_at = ? where id = ?").params(ts(now), p.tokenId()).update();
        Instant idle = min(now.plus(lifetimes.idle(p.session().contextType())), p.absoluteExpiresAt());
        jdbc.sql("update iam.auth_session set idle_expires_at = ? where id = ?").params(ts(idle), p.session().id())
                .update();
        return new Result.Accepted<>(grant(p.session(), idle, now));
    }

    /** FR-AUTH-007: logout ends the session the token belongs to, whatever state that token is in. */
    @Transactional
    public void end(String refreshToken) {
        find(refreshToken).filter(p -> !p.revoked()).ifPresent(p -> {
            revoke(p.session(), "LOGOUT", clock.instant());
            audit.record(AuditEntry.success(p.session().userId(), "LOGOUT", AUTH_SESSION, p.session().id(), null));
        });
    }

    /**
     * Checks an access token on every authenticated request (NFR-SEC-12: revocation effective within 60 s;
     * here at once). An ended session wins over expiry: the client must sign in again, not refresh.
     */
    public Result<VerifiedSession> verify(String accessToken) {
        Optional<AccessTokens.Genuine> genuine = accessTokens.read(accessToken);
        if (genuine.isEmpty()) {
            return rejected(SessionRejection.INVALID);
        }
        if (!isActive(genuine.get().session().sessionId())) {
            return rejected(SessionRejection.ENDED);
        }
        if (!clock.instant().isBefore(genuine.get().expiresAt())) {
            return rejected(SessionRejection.EXPIRED);
        }
        return new Result.Accepted<>(genuine.get().session());
    }

    /** The idle limit is not checked: a refresh always moves it past the access token's expiry. */
    private boolean isActive(UUID sessionId) {
        return jdbc.sql("""
                select exists (select 1 from iam.auth_session
                               where id = ? and revoked_at is null and absolute_expires_at > ?)
                """).params(sessionId, ts(clock.instant())).query(Boolean.class).single();
    }

    private SessionGrant grant(Session session, Instant refreshExpiresAt, Instant now) {
        String access = accessTokens.issue(session.id(), session.userId(), session.contextType(), session.amr(),
                session.authTime(), now);
        return new SessionGrant(access, now.plus(AccessTokens.TTL), newRefreshToken(session.id(), refreshExpiresAt, now),
                refreshExpiresAt, session.contextType());
    }

    private Optional<Presented> find(String refreshToken) {
        if (refreshToken == null) {
            return Optional.empty();
        }
        return jdbc.sql("""
                select rt.id, rt.used_at, s.id, s.user_id, s.context_type, s.amr, s.created_at, s.revoked_at,
                       s.idle_expires_at, s.absolute_expires_at
                from iam.refresh_token rt join iam.auth_session s on s.id = rt.session_id
                where rt.token_hash = ?
                for update of s, rt
                """).param(RefreshTokens.hash(refreshToken)).query((rs, n) -> new Presented(
                        rs.getObject(1, UUID.class), rs.getObject(2) != null,
                        new Session(rs.getObject(3, UUID.class), rs.getObject(4, UUID.class),
                                ContextType.valueOf(rs.getString(5)), List.of((String[]) rs.getArray(6).getArray()),
                                rs.getObject(7, OffsetDateTime.class).toInstant()),
                        rs.getObject(8) != null, rs.getObject(9, OffsetDateTime.class).toInstant(),
                        rs.getObject(10, OffsetDateTime.class).toInstant()))
                .optional();
    }

    private void revoke(Session session, String reason, Instant now) {
        jdbc.sql("update iam.auth_session set revoked_at = ?, revoke_reason = ? where id = ? and revoked_at is null")
                .params(ts(now), reason, session.id()).update();
    }

    /** The session is the token family (SDS 03 §5.1 family_id): reuse of any token ends the session. */
    private String newRefreshToken(UUID sessionId, Instant expiresAt, Instant now) {
        String token = RefreshTokens.newToken();
        jdbc.sql("""
                insert into iam.refresh_token (id, session_id, family_id, token_hash, issued_at, expires_at)
                values (?, ?, ?, ?, ?, ?)
                """).params(Ids.newId(clock), sessionId, sessionId, RefreshTokens.hash(token), ts(now), ts(expiresAt))
                .update();
        return token;
    }

    private static <T> Result<T> rejected(SessionRejection reason) {
        return new Result.Rejected<>(reason);
    }

    private static String truncate(String userAgent) {
        return userAgent == null || userAgent.length() <= 512 ? userAgent : userAgent.substring(0, 512);
    }

    private static Instant min(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }

    private static OffsetDateTime ts(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
