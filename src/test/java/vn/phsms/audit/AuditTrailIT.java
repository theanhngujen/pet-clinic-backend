package vn.phsms.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static vn.phsms.support.Fixtures.freshPhone;
import static vn.phsms.support.Fixtures.registration;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import vn.phsms.support.ApiIT;

/** Audit trail: written with the change, insert-only, sealed in a hash chain by J10 (NFR-AUD-01, SDS 06 §8). */
@Tag("NFR-AUD-01")
class AuditTrailIT extends ApiIT {

    private static Connection jobs() throws SQLException {
        return connectAs("phsms_jobs", JOBS_PASSWORD);
    }

    private static Long seal(Connection c) throws SQLException {
        try (var rs = c.createStatement().executeQuery("select audit.seal_pending()")) {
            rs.next();
            long id = rs.getLong(1);
            return rs.wasNull() ? null : id;
        }
    }

    private static Long brokenSeal(Connection c) throws SQLException {
        try (var rs = c.createStatement().executeQuery("select audit.verify_chain()")) {
            rs.next();
            long id = rs.getLong(1);
            return rs.wasNull() ? null : id;
        }
    }

    private static long insertEvent(Connection c, String action) throws SQLException {
        try (var st = c.prepareStatement("""
                insert into audit.audit_event (id, occurred_at, action, target_type, outcome, request_id)
                values (?, now(), ?, 'TEST', 'SUCCESS', 'test')
                """)) {
            st.setObject(1, UUID.randomUUID());
            st.setString(2, action);
            st.executeUpdate();
        }
        // The app role may insert but not read audit rows; currval only needs sequence usage.
        try (var rs = c.createStatement().executeQuery("select currval('audit.audit_event_seq_seq')")) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private static int timesSealed(Connection c, long seq) throws SQLException {
        try (var st = c.prepareStatement("select count(*) from audit.audit_seal where ? = any(seqs)")) {
            st.setLong(1, seq);
            var rs = st.executeQuery();
            rs.next();
            return rs.getInt(1);
        }
    }

    @Test
    void registrationAndVerificationAreAudited() throws Exception {
        String phone = freshPhone();
        String challenge = api.post("/auth/register", registration(phone)).json().get("challengeId").asText();
        api.post("/auth/verifications/" + challenge + "/confirm", "{\"code\":\"" + sentCode(phone) + "\"}");

        try (var c = connectAsOwner(); var st = c.prepareStatement("""
                select e.action, e.outcome, e.request_id from audit.audit_event e
                join iam.otp_challenge oc on oc.user_id = e.target_id
                where oc.id = ?::uuid and e.target_type = 'USER_ACCOUNT' order by e.seq
                """)) {
            st.setString(1, challenge);
            var rs = st.executeQuery();
            List<String> actions = new ArrayList<>();
            while (rs.next()) {
                actions.add(rs.getString(1));
                assertThat(rs.getString(2)).isEqualTo("SUCCESS");
                assertThat(rs.getString(3)).isNotBlank();
            }
            assertThat(actions).containsExactly("USER_REGISTERED", "CONTACT_VERIFIED");
        }
    }

    @Test
    void failedCodeAttemptIsAuditedAsSecurityEvent() throws Exception {
        String phone = freshPhone();
        String challenge = api.post("/auth/register", registration(phone)).json().get("challengeId").asText();
        String wrong = sentCode(phone).equals("000000") ? "111111" : "000000";
        api.post("/auth/verifications/" + challenge + "/confirm", "{\"code\":\"" + wrong + "\"}");

        try (var c = connectAsOwner(); var st = c.prepareStatement("""
                select e.outcome, e.ip_hash from audit.audit_event e
                join iam.otp_challenge oc on oc.user_id = e.target_id
                where oc.id = ?::uuid and e.action = 'CONTACT_VERIFICATION_FAILED'
                """)) {
            st.setString(1, challenge);
            var rs = st.executeQuery();
            assertThat(rs.next()).isTrue();
            assertThat(rs.getString(1)).isEqualTo("FAILURE");
            assertThat(rs.getString(2)).isNotBlank();
        }
    }

    @Test
    void appRoleCanAppendButNotReadChangeOrDeleteAuditRows() throws Exception {
        try (var app = connectAsApp()) {
            long seq = insertEvent(app, "INSERT_ONLY_PROBE");
            assertThatThrownBy(() -> app.createStatement().executeQuery("select * from audit.audit_event limit 1"))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> app.createStatement().executeUpdate(
                    "update audit.audit_event set action = 'X' where seq = " + seq)).isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> app.createStatement().executeUpdate(
                    "delete from audit.audit_event where seq = " + seq)).isInstanceOf(SQLException.class);
        }
    }

    @Test
    void tc_db_040_sealingSkipsInFlightRowsAndSealsEachRowOnce() throws Exception {
        try (var a = connectAsApp(); var b = connectAsApp(); var c = connectAsApp(); var job = jobs()) {
            a.setAutoCommit(false);
            b.setAutoCommit(false);
            c.setAutoCommit(false);
            long seqA = insertEvent(a, "TC_DB_040_A");
            long seqB = insertEvent(b, "TC_DB_040_B");
            long seqC = insertEvent(c, "TC_DB_040_C");
            b.commit();
            c.commit();

            seal(job);
            assertThat(timesSealed(job, seqA)).isZero();
            assertThat(timesSealed(job, seqB)).as("row committed after an older in-flight tx waits").isZero();
            assertThat(timesSealed(job, seqC)).isZero();

            a.commit();
            seal(job);
            seal(job);
            assertThat(List.of(timesSealed(job, seqA), timesSealed(job, seqB), timesSealed(job, seqC)))
                    .containsOnly(1);
            assertThat(brokenSeal(job)).as("chain verifies").isNull();
        }
    }

    @Test
    void tc_db_041_verifierFindsTheFirstTamperedBatch() throws Exception {
        long seq;
        Long sealId;
        try (var app = connectAsApp(); var job = jobs()) {
            seq = insertEvent(app, "TC_DB_041");
            sealId = seal(job);
            assertThat(sealId).isNotNull();
            assertThat(brokenSeal(job)).isNull();
        }
        try (var owner = connectAsOwner()) {
            owner.setAutoCommit(false);
            owner.createStatement().execute("alter table audit.audit_event disable trigger user");
            owner.createStatement().executeUpdate("update audit.audit_event set action = 'TAMPERED' where seq = " + seq);
            try (var rs = owner.createStatement().executeQuery("select audit.verify_chain()")) {
                rs.next();
                assertThat(rs.getLong(1)).isEqualTo(sealId);
            }
            owner.rollback();
        }
    }

    @Test
    void tc_db_043_partitionForNextMonthExistsWithSeqAndTimePrimaryKey() throws Exception {
        try (var app = connectAsApp()) {
            int inserted = app.createStatement().executeUpdate("""
                    insert into audit.audit_event (id, occurred_at, action, target_type, outcome, request_id)
                    values (gen_random_uuid(), date_trunc('month', now()) + interval '1 month 1 day',
                            'TC_DB_043', 'TEST', 'SUCCESS', 'test')
                    """);
            assertThat(inserted).isEqualTo(1);
        }
        try (var owner = connectAsOwner(); var rs = owner.createStatement().executeQuery("""
                select string_agg(a.attname, ',' order by k.ord)
                from pg_constraint con
                cross join lateral unnest(con.conkey) with ordinality k(attnum, ord)
                join pg_attribute a on a.attrelid = con.conrelid and a.attnum = k.attnum
                where con.conrelid = 'audit.audit_event'::regclass and con.contype = 'p'
                """)) {
            rs.next();
            assertThat(rs.getString(1)).isEqualTo("seq,occurred_at");
        }
    }

    @Test
    void sealsCannotBeRewritten() throws Exception {
        try (var app = connectAsApp(); var job = jobs()) {
            insertEvent(app, "SEAL_GUARD");
            seal(job);
        }
        try (var owner = connectAsOwner()) {
            assertThatThrownBy(() -> owner.createStatement().executeUpdate(
                    "update audit.audit_seal set chain_hash = 'x'")).isInstanceOf(SQLException.class);
        }
    }
}
