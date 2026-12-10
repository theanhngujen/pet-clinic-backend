package vn.phsms.identity.internal;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import vn.phsms.audit.AuditWriter;
import vn.phsms.audit.AuditWriter.AuditEntry;
import vn.phsms.shared.Ids;

/**
 * Sessions and their rotating refresh tokens (SDS 06 §2.2). A session has one active context; the
 * refresh token family is the session.
 */
@Component
class Sessions {

    private static final String AUTH_SESSION = "AUTH_SESSION";

    private final JdbcClient jdbc;
    private final Clock clock;
    private final SessionLifetimes lifetimes;
    private final AuditWriter audit;

    Sessions(JdbcClient jdbc, Clock clock, SessionLifetimes lifetimes, AuditWriter audit) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.lifetimes = lifetimes;
        this.audit = audit;
    }

    /** The one active context of a session (SDS 06 §2.4); the database allows the same three values. */
    enum ContextType { OWNER, STAFF, PLATFORM }

    /** What an access token is issued from. */
    record Session(UUID id, UUID userId, ContextType contextType, List<String> amr, Instant authTime) {
    }

    /** A session with the refresh token the client receives once, as a cookie. */
    record Issued(Session session, String refreshToken, Instant refreshExpiresAt) {
    }

    /** Starts an OWNER session after a password sign-in (staff contexts come from a context switch, PHS-05). */
    Issued start(UUID userId, String ipHash, String userAgent, Instant now) {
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
                        truncate(userAgent), ipHash, ts(now)).update();
        Session session = new Session(id, userId, context, amr, now);
        return new Issued(session, newRefreshToken(id, idle, now), idle);
    }

    sealed interface Rotation {
        record Rotated(Issued issued) implements Rotation {
        }

        /** Unknown token. */
        record Invalid() implements Rotation {
        }

        /** The session ended: revoked, idle or absolute timeout, or this call detected token reuse. */
        record Ended() implements Rotation {
        }
    }

    private record Presented(UUID tokenId, boolean used, Session session, boolean revoked, Instant idleExpiresAt,
                             Instant absoluteExpiresAt) {
    }

    /**
     * Rotates a refresh token (SDS 06 §2.3). A token that was already used means a copy is in other hands:
     * the whole family (the session) is revoked and the event audited (TC-SEC-056). Failures return
     * normally so that revocation commits.
     */
    @Transactional
    Rotation rotate(String refreshToken) {
        Instant now = clock.instant();
        Optional<Presented> found = find(refreshToken);
        if (found.isEmpty()) {
            return new Rotation.Invalid();
        }
        Presented p = found.get();
        if (p.used()) {
            if (!p.revoked()) {
                revoke(p.session(), "REFRESH_TOKEN_REUSE", now);
                audit.record(AuditEntry.failure(p.session().userId(), "REFRESH_TOKEN_REUSED", AUTH_SESSION,
                        p.session().id(), "SESSION_REVOKED", null));
            }
            return new Rotation.Ended();
        }
        if (p.revoked() || !now.isBefore(p.idleExpiresAt()) || !now.isBefore(p.absoluteExpiresAt())) {
            return new Rotation.Ended();
        }
        jdbc.sql("update iam.refresh_token set used_at = ? where id = ?").params(ts(now), p.tokenId()).update();
        Instant idle = min(now.plus(lifetimes.idle(p.session().contextType())), p.absoluteExpiresAt());
        jdbc.sql("update iam.auth_session set idle_expires_at = ? where id = ?").params(ts(idle), p.session().id())
                .update();
        String token = newRefreshToken(p.session().id(), idle, now);
        return new Rotation.Rotated(new Issued(p.session(), token, idle));
    }

    /** FR-AUTH-007: logout revokes the session the token belongs to, whatever state that token is in. */
    @Transactional
    void end(String refreshToken) {
        find(refreshToken).filter(p -> !p.revoked()).ifPresent(p -> {
            revoke(p.session(), "LOGOUT", clock.instant());
            audit.record(AuditEntry.success(p.session().userId(), "LOGOUT", AUTH_SESSION, p.session().id(), null));
        });
    }

    /**
     * Checked on every authenticated request (NFR-SEC-12: revocation effective within 60 s; here at once).
     * The idle limit is not checked: a refresh always moves it past the access token's expiry.
     */
    boolean isActive(UUID sessionId) {
        return jdbc.sql("""
                select exists (select 1 from iam.auth_session
                               where id = ? and revoked_at is null and absolute_expires_at > ?)
                """).params(sessionId, ts(clock.instant())).query(Boolean.class).single();
    }

    private Optional<Presented> find(String refreshToken) {
        return jdbc.sql("""
                select rt.id, rt.used_at, s.id, s.user_id, s.context_type, s.amr, s.created_at, s.revoked_at,
                       s.idle_expires_at, s.absolute_expires_at
                from iam.refresh_token rt join iam.auth_session s on s.id = rt.session_id
                where rt.token_hash = ?
                for update of s, rt
                """).param(RefreshTokens.hash(refreshToken)).query((rs, n) -> new Presented(
                        rs.getObject(1, UUID.class), rs.getObject(2) != null,
                        new Session(rs.getObject(3, UUID.class), rs.getObject(4, UUID.class), ContextType.valueOf(rs.getString(5)),
                                List.of((String[]) rs.getArray(6).getArray()),
                                rs.getObject(7, OffsetDateTime.class).toInstant()),
                        rs.getObject(8) != null, rs.getObject(9, OffsetDateTime.class).toInstant(),
                        rs.getObject(10, OffsetDateTime.class).toInstant()))
                .optional();
    }

    private void revoke(Session session, String reason, Instant now) {
        jdbc.sql("update iam.auth_session set revoked_at = ?, revoke_reason = ? where id = ? and revoked_at is null")
                .params(ts(now), reason, session.id()).update();
    }

    /** The session is the token family (SDS 03 §5.1 family_id): reuse of any token revokes the session. */
    private String newRefreshToken(UUID sessionId, Instant expiresAt, Instant now) {
        String token = RefreshTokens.newToken();
        jdbc.sql("""
                insert into iam.refresh_token (id, session_id, family_id, token_hash, issued_at, expires_at)
                values (?, ?, ?, ?, ?, ?)
                """).params(Ids.newId(clock), sessionId, sessionId, RefreshTokens.hash(token), ts(now), ts(expiresAt))
                .update();
        return token;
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
