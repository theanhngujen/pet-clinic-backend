package vn.phsms.identity.internal.session;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Persistence of {@link AuthSession} and its refresh tokens in {@code iam.auth_session} and {@code iam.refresh_token} (Q10). */
@Component
class AuthSessions {

    /** A refresh token as presented: its row, whether it was used, and its locked session. */
    record Presented(UUID tokenId, boolean used, AuthSession session) {
    }

    private final JdbcClient jdbc;

    AuthSessions(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void insert(AuthSession session, ClientDetails client) {
        jdbc.sql("""
                insert into iam.auth_session (id, user_id, context_type, amr, idle_expires_at, absolute_expires_at,
                                              user_agent, ip_hash, created_at)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """).params(session.id(), session.userId(), session.contextType().name(),
                        session.amr().toArray(String[]::new), ts(session.idleExpiresAt()),
                        ts(session.absoluteExpiresAt()), truncate(client.userAgent()), client.ipHash(),
                        ts(session.authTime()))
                .update();
    }

    /** Locks the token and its session, so two refreshes with one token run one after the other. */
    Optional<Presented> findByRefreshTokenHash(String tokenHash) {
        return jdbc.sql("""
                select rt.id, rt.used_at, s.id, s.user_id, s.context_type, s.amr, s.created_at, s.idle_expires_at,
                       s.absolute_expires_at, s.step_up_at, s.revoked_at, s.revoke_reason
                from iam.refresh_token rt join iam.auth_session s on s.id = rt.session_id
                where rt.token_hash = ?
                for update of s, rt
                """).param(tokenHash).query((rs, n) -> new Presented(rs.getObject(1, UUID.class), rs.getObject(2) != null,
                        session(rs, 3)))
                .optional();
    }

    /** Writes what a session's transitions change: the idle limit and the revocation. */
    void save(AuthSession session) {
        jdbc.sql("""
                update iam.auth_session set idle_expires_at = ?, step_up_at = ?, revoked_at = ?, revoke_reason = ?
                where id = ?
                """).params(ts(session.idleExpiresAt()), ts(session.stepUpAt()), ts(session.revokedAt()),
                        session.revokeReason(), session.id())
                .update();
    }

    /** The session is the token family (SDS 03 §5.1 family_id). */
    void insertRefreshToken(UUID tokenId, UUID sessionId, String tokenHash, Instant issuedAt, Instant expiresAt) {
        jdbc.sql("""
                insert into iam.refresh_token (id, session_id, family_id, token_hash, issued_at, expires_at)
                values (?, ?, ?, ?, ?, ?)
                """).params(tokenId, sessionId, sessionId, tokenHash, ts(issuedAt), ts(expiresAt)).update();
    }

    void markRefreshTokenUsed(UUID tokenId, Instant now) {
        jdbc.sql("update iam.refresh_token set used_at = ? where id = ?").params(ts(now), tokenId).update();
    }

    /** What a request needs from an active session: its last step-up, which may be null. */
    record Active(Instant stepUpAt) {
    }

    /**
     * The session if it is not revoked and within the absolute limit. The idle limit is not checked: a refresh moves
     * it past the access token's expiry.
     */
    Optional<Active> findActive(UUID sessionId, Instant now) {
        return jdbc.sql("""
                select step_up_at from iam.auth_session
                where id = ? and revoked_at is null and absolute_expires_at > ?
                """).params(sessionId, ts(now)).query((rs, n) -> new Active(instant(rs, 1))).optional();
    }

    /** The session, locked for update. */
    Optional<AuthSession> findForUpdate(UUID sessionId) {
        return jdbc.sql(SESSION_COLUMNS + " from iam.auth_session s where s.id = ? for update")
                .param(sessionId).query((rs, n) -> session(rs, 1)).optional();
    }

    /** The user's sessions that are not revoked yet, locked for update; some may have timed out. */
    List<AuthSession> findUnrevokedOfUser(UUID userId) {
        return jdbc.sql(SESSION_COLUMNS + " from iam.auth_session s where s.user_id = ? and s.revoked_at is null for update")
                .param(userId).query((rs, n) -> session(rs, 1)).list();
    }

    /** FR-AUTH-007: the user's active sessions, newest first. */
    List<SessionInfo> listActive(UUID userId, Instant now) {
        return jdbc.sql("""
                select id, context_type, created_at, idle_expires_at, user_agent from iam.auth_session
                where user_id = ? and revoked_at is null and idle_expires_at > ? and absolute_expires_at > ?
                order by created_at desc, id desc
                """).params(userId, ts(now), ts(now))
                .query((rs, n) -> new SessionInfo(rs.getObject(1, UUID.class), ContextType.valueOf(rs.getString(2)),
                        instant(rs, 3), instant(rs, 4), rs.getString(5)))
                .list();
    }

    private static final String SESSION_COLUMNS = """
            select s.id, s.user_id, s.context_type, s.amr, s.created_at, s.idle_expires_at, s.absolute_expires_at,
                   s.step_up_at, s.revoked_at, s.revoke_reason""";

    /** Maps the ten session columns starting at {@code first}, in {@link #SESSION_COLUMNS} order. */
    private static AuthSession session(ResultSet rs, int first) throws SQLException {
        return new AuthSession(rs.getObject(first, UUID.class), rs.getObject(first + 1, UUID.class),
                ContextType.valueOf(rs.getString(first + 2)), List.of((String[]) rs.getArray(first + 3).getArray()),
                instant(rs, first + 4), instant(rs, first + 5), instant(rs, first + 6), instant(rs, first + 7),
                instant(rs, first + 8), rs.getString(first + 9));
    }

    private static String truncate(String userAgent) {
        return userAgent == null || userAgent.length() <= 512 ? userAgent : userAgent.substring(0, 512);
    }

    private static Instant instant(ResultSet rs, int column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static OffsetDateTime ts(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }
}
