package vn.phsms;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

import vn.phsms.support.PostgresIT;

/** Flyway baseline, database roles and physical conventions (SDS 03 §1, §2, §8). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class DatabaseBaselineIT extends PostgresIT {

    /**
     * Tables that are deliberately not tenant-scoped. Every entry needs a reason; TC-DB-003 fails
     * for any other table without the tenant key, its uq_&lt;t&gt;_org_id key and forced RLS.
     */
    private static final List<String> GLOBAL_TABLES = List.of(
            // One platform identity per person across organizations (DEC-01, SDS 03 §5.1).
            "iam.user_account", "iam.user_contact", "iam.credential", "iam.otp_challenge", "iam.consent_record",
            "iam.auth_session", "iam.refresh_token", "iam.totp_secret", "iam.login_challenge",
            // Platform and tenant events in one insert-only chain; org_id is nullable for platform events.
            // Tenant-scoped reads go through the audit query API (NFR-AUD-03, PHS-29).
            "audit.audit_event", "audit.audit_seal");

    /** Catalog query of TC-DB-003: tenant tables that break the SDS 03 §1 conventions. */
    private static final String NON_CONFORMING_TENANT_TABLES = """
            select n.nspname || '.' || c.relname as table_name
            from pg_class c
            join pg_namespace n on n.oid = c.relnamespace
            where c.relkind in ('r', 'p')
              and not c.relispartition
              and n.nspname not in ('pg_catalog', 'information_schema', 'public', 'infra')
              and n.nspname not like 'pg\\_%'
              and (n.nspname || '.' || c.relname) <> all (?)
              and (
                    not exists (select 1 from pg_attribute a
                                where a.attrelid = c.oid and a.attname = 'org_id'
                                  and a.attnotnull and not a.attisdropped)
                 or not exists (select 1 from pg_constraint k
                                where k.conrelid = c.oid and k.contype = 'u'
                                  and k.conname = 'uq_' || c.relname || '_org_id')
                 or not c.relrowsecurity
                 or not c.relforcerowsecurity)
            order by 1
            """;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    Flyway flyway;

    @Test
    void tc_db_001_migrationsApplyAndValidate() {
        assertThat(flyway.info().pending()).isEmpty();
        flyway.validate();

        List<String> extensions = jdbc.sql("select extname from pg_extension").query(String.class).list();
        assertThat(extensions).contains("pg_trgm", "unaccent", "btree_gist", "citext");

        String volatility = jdbc.sql("""
                select p.provolatile from pg_proc p join pg_namespace n on n.oid = p.pronamespace
                where n.nspname = 'public' and p.proname = 'f_unaccent_lower'
                """).query(String.class).single();
        assertThat(volatility).as("f_unaccent_lower must be IMMUTABLE").isEqualTo("i");

        assertThat(jdbc.sql("select public.f_unaccent_lower(?)").param("Nguyễn Thị Hồng").query(String.class).single())
                .isEqualTo("nguyen thi hong");
    }

    @Test
    void databaseRolesFollowLeastPrivilege() {
        List<String> roles = jdbc.sql("""
                select rolname from pg_roles
                where rolname like 'phsms\\_%' and not rolsuper and not rolbypassrls and not rolcreaterole
                order by 1
                """).query(String.class).list();
        assertThat(roles).containsExactly("phsms_app", "phsms_jobs", "phsms_owner", "phsms_report", "phsms_xread");

        assertThat(jdbc.sql("select rolcanlogin from pg_roles where rolname = 'phsms_report'")
                .query(Boolean.class).single()).isFalse();
        assertThat(jdbc.sql("select pg_get_userbyid(datdba) from pg_database where datname = current_database()")
                .query(String.class).single()).isEqualTo("phsms_owner");
        assertThat(jdbc.sql("select current_user").query(String.class).single()).isEqualTo("phsms_app");
    }

    @Test
    void applicationRoleCannotRunDdl() throws SQLException {
        try (Connection app = connectAsApp(); Statement st = app.createStatement()) {
            assertThatThrownBy(() -> st.execute("create table infra.ddl_probe (id int)"))
                    .isInstanceOf(SQLException.class).hasMessageContaining("permission denied");
            assertThatThrownBy(() -> st.execute("create table public.ddl_probe (id int)"))
                    .isInstanceOf(SQLException.class).hasMessageContaining("permission denied");
            assertThatThrownBy(() -> st.execute("create schema ddl_probe"))
                    .isInstanceOf(SQLException.class).hasMessageContaining("permission denied");
        }
    }

    @Test
    void tc_db_003_everyTenantTableHasTenantKeyAndForcedRls() throws SQLException {
        assertThat(nonConformingTables(jdbc)).isEmpty();
    }

    @Test
    void tc_db_003_checkDetectsANonConformingTable() throws SQLException {
        // Guards against a vacuous TC-DB-003: a module table without org_id/RLS must be reported.
        try (Connection owner = connectAsOwner()) {
            owner.setAutoCommit(false);
            try (Statement st = owner.createStatement()) {
                st.execute("create schema probe_module");
                st.execute("create table probe_module.thing (id uuid primary key)");
                assertThat(nonConformingTables(owner)).containsExactly("probe_module.thing");
            } finally {
                owner.rollback();
            }
        }
    }

    @Test
    void tc_db_051_timestamptzRoundTripIsIndependentOfJvmTimeZone() throws SQLException {
        OffsetDateTime instant = OffsetDateTime.of(2026, 12, 31, 17, 30, 0, 0, ZoneOffset.UTC);
        LocalDate businessDate = LocalDate.of(2027, 1, 1);
        TimeZone original = TimeZone.getDefault();
        try (Connection owner = connectAsOwner(); Statement st = owner.createStatement()) {
            st.execute("create table infra.tz_probe (at timestamptz not null, business_date date not null)");
            try {
                TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
                try (Connection utc = connectAsOwner();
                     var insert = utc.prepareStatement("insert into infra.tz_probe values (?, ?)")) {
                    insert.setObject(1, instant);
                    insert.setObject(2, businessDate);
                    insert.executeUpdate();
                }
                TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
                try (Connection hcm = connectAsOwner(); Statement read = hcm.createStatement();
                     ResultSet rs = read.executeQuery("select at, business_date from infra.tz_probe")) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getObject(1, OffsetDateTime.class).toInstant()).isEqualTo(instant.toInstant());
                    assertThat(rs.getObject(2, LocalDate.class)).isEqualTo(businessDate);
                }
            } finally {
                TimeZone.setDefault(original);
                st.execute("drop table infra.tz_probe");
            }
        }
    }

    private static List<String> nonConformingTables(JdbcClient jdbc) {
        return jdbc.sql(NON_CONFORMING_TENANT_TABLES).param(GLOBAL_TABLES.toArray(String[]::new))
                .query(String.class).list();
    }

    private static List<String> nonConformingTables(Connection connection) throws SQLException {
        try (var ps = connection.prepareStatement(NON_CONFORMING_TENANT_TABLES)) {
            ps.setArray(1, connection.createArrayOf("text", GLOBAL_TABLES.toArray()));
            List<String> result = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(rs.getString(1));
                }
            }
            return result;
        }
    }
}
