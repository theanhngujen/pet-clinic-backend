package vn.phsms.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import vn.phsms.support.PostgresIT;

/** Database guarantees of the identity schema with no API view. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class IdentityDatabaseIT extends PostgresIT {

    private static UUID insertUser(Connection c) throws SQLException {
        UUID id = UUID.randomUUID();
        try (var st = c.prepareStatement("""
                insert into iam.user_account (id, status, display_name, created_at, updated_at)
                values (?, 'ACTIVE', 'Probe', now(), now())
                """)) {
            st.setObject(1, id);
            st.executeUpdate();
        }
        return id;
    }

    private static void insertVerifiedPhone(Connection c, UUID userId, String phone) throws SQLException {
        try (var st = c.prepareStatement("""
                insert into iam.user_contact (id, user_id, type, value, verified_at, "primary", created_at)
                values (?, ?, 'PHONE', ?, now(), true, now())
                """)) {
            st.setObject(1, UUID.randomUUID());
            st.setObject(2, userId);
            st.setString(3, phone);
            st.executeUpdate();
        }
    }

    @Test
    @Tag("BR-DAT-012")
    void tc_db_027_verifiedPhoneBelongsToOneActiveIdentity() throws Exception {
        try (var app = connectAsApp()) {
            insertVerifiedPhone(app, insertUser(app), "+84912000027");
            UUID second = insertUser(app);
            assertThatThrownBy(() -> insertVerifiedPhone(app, second, "+84912000027"))
                    .isInstanceOf(SQLException.class)
                    .satisfies(e -> assertThat(((SQLException) e).getSQLState()).isEqualTo("23505"));
        }
    }

    @Test
    @Tag("J13")
    void tc_nj_022_purgeRemovesOtpChallengesOlderThanOneDayAndKeepsRecentOnes() throws Exception {
        UUID old = UUID.randomUUID();
        UUID recent = UUID.randomUUID();
        try (var app = connectAsApp(); var st = app.prepareStatement("""
                insert into iam.otp_challenge (id, purpose, channel, destination_hash, code_hash, expires_at, created_at)
                values (?, 'VERIFY_CONTACT', 'SMS', 'd', 'c', now() - ?::interval + interval '5 minutes', now() - ?::interval)
                """)) {
            for (var row : new Object[][] {{old, "25 hours"}, {recent, "23 hours"}}) {
                st.setObject(1, row[0]);
                st.setString(2, (String) row[1]);
                st.setString(3, (String) row[1]);
                st.executeUpdate();
            }
        }
        try (var jobs = connectAs("phsms_jobs", JOBS_PASSWORD)) {
            // Q12: identity cleans its own tables; the infrastructure purge leaves them alone.
            jobs.createStatement().execute("select infra.run_technical_purge(now())");
            var rs = jobs.createStatement().executeQuery(
                    "select count(*) from iam.otp_challenge where id in ('" + old + "', '" + recent + "')");
            assertThat(rs.next()).isTrue();
            assertThat(rs.getInt(1)).isEqualTo(2);
            jobs.createStatement().execute("select iam.purge_expired(now())");
        }
        try (var owner = connectAsOwner(); var st = owner.prepareStatement(
                "select id from iam.otp_challenge where id in (?, ?)")) {
            st.setObject(1, old);
            st.setObject(2, recent);
            var rs = st.executeQuery();
            assertThat(rs.next()).isTrue();
            assertThat(rs.getObject(1, UUID.class)).isEqualTo(recent);
            assertThat(rs.next()).isFalse();
        }
    }

    @Test
    @Tag("J13")
    void tc_nj_022_purgeRemovesRefreshTokensOneDayAfterExpiryAndKeepsTheSession() throws Exception {
        UUID session = UUID.randomUUID();
        UUID old = UUID.randomUUID();
        UUID recent = UUID.randomUUID();
        try (var app = connectAsApp()) {
            UUID user = insertUser(app);
            try (var st = app.prepareStatement("""
                    insert into iam.auth_session (id, user_id, context_type, amr, idle_expires_at, absolute_expires_at,
                                                  created_at)
                    values (?, ?, 'OWNER', '{pwd}', now(), now(), now() - interval '3 days')
                    """)) {
                st.setObject(1, session);
                st.setObject(2, user);
                st.executeUpdate();
            }
            try (var st = app.prepareStatement("""
                    insert into iam.refresh_token (id, session_id, family_id, token_hash, issued_at, expires_at)
                    values (?, ?, ?, ?, now() - interval '3 days', now() - ?::interval)
                    """)) {
                for (var row : new Object[][] {{old, "25 hours"}, {recent, "23 hours"}}) {
                    st.setObject(1, row[0]);
                    st.setObject(2, session);
                    st.setObject(3, session);
                    st.setString(4, row[0].toString());
                    st.setString(5, (String) row[1]);
                    st.executeUpdate();
                }
            }
        }
        try (var jobs = connectAs("phsms_jobs", JOBS_PASSWORD)) {
            jobs.createStatement().execute("select iam.purge_expired(now())");
        }
        try (var owner = connectAsOwner(); var st = owner.prepareStatement("""
                select (select array_agg(id) from iam.refresh_token where session_id = ?)::text,
                       exists (select 1 from iam.auth_session where id = ?)
                """)) {
            st.setObject(1, session);
            st.setObject(2, session);
            var rs = st.executeQuery();
            rs.next();
            assertThat(rs.getString(1)).isEqualTo("{" + recent + "}");
            assertThat(rs.getBoolean(2)).isTrue();
        }
    }

    @Test
    @Tag("J13")
    void tc_nj_022_purgeRemovesLoginChallengesOneDayAfterExpiry() throws Exception {
        UUID old = UUID.randomUUID();
        UUID recent = UUID.randomUUID();
        try (var app = connectAsApp()) {
            UUID user = insertUser(app);
            try (var st = app.prepareStatement("""
                    insert into iam.login_challenge (id, user_id, expires_at, created_at)
                    values (?, ?, now() - ?::interval, now() - ?::interval - interval '5 minutes')
                    """)) {
                for (var row : new Object[][] {{old, "25 hours"}, {recent, "23 hours"}}) {
                    st.setObject(1, row[0]);
                    st.setObject(2, user);
                    st.setString(3, (String) row[1]);
                    st.setString(4, (String) row[1]);
                    st.executeUpdate();
                }
            }
        }
        try (var jobs = connectAs("phsms_jobs", JOBS_PASSWORD)) {
            jobs.createStatement().execute("select iam.purge_expired(now())");
        }
        try (var owner = connectAsOwner(); var st = owner.prepareStatement(
                "select id from iam.login_challenge where id in (?, ?)")) {
            st.setObject(1, old);
            st.setObject(2, recent);
            var rs = st.executeQuery();
            assertThat(rs.next()).isTrue();
            assertThat(rs.getObject(1, UUID.class)).isEqualTo(recent);
            assertThat(rs.next()).isFalse();
        }
    }

    @Test
    @Tag("FR-AUTH-006")
    void recoveryCodesNeedAConfirmedSecret() throws Exception {
        try (var app = connectAsApp()) {
            UUID user = insertUser(app);
            assertThatThrownBy(() -> app.createStatement().execute("""
                    insert into iam.totp_secret (user_id, secret_enc, key_id, recovery_codes_hash, created_at)
                    values ('%s', '\\x00', 'k1', '{h}', now())
                    """.formatted(user)))
                    .isInstanceOf(SQLException.class)
                    .satisfies(e -> assertThat(((SQLException) e).getSQLState()).isEqualTo("23514"));
        }
    }
}
