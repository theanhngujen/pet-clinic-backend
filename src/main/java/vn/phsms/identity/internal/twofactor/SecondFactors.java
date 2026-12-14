package vn.phsms.identity.internal.twofactor;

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

import vn.phsms.shared.FieldEncryption;

/**
 * Persistence of {@link SecondFactor} in {@code iam.totp_secret} (Q10). The secret is stored only encrypted, bound to
 * its user's row (TC-SEC-072).
 */
@Component
class SecondFactors {

    private final JdbcClient jdbc;
    private final FieldEncryption encryption;

    SecondFactors(JdbcClient jdbc, FieldEncryption encryption) {
        this.jdbc = jdbc;
        this.encryption = encryption;
    }

    /** The user's second factor, confirmed or pending, locked for update. */
    Optional<SecondFactor> findForUpdate(UUID userId) {
        return jdbc.sql("""
                select secret_enc, key_id, created_at, confirmed_at, recovery_codes_hash, last_used_step
                from iam.totp_secret where user_id = ? for update
                """).param(userId).query((rs, n) -> new SecondFactor(userId,
                        encryption.decrypt(new FieldEncryption.Encrypted(rs.getBytes(1), rs.getString(2)), context(userId)),
                        instant(rs, 3), instant(rs, 4), List.of((String[]) rs.getArray(5).getArray()),
                        rs.getObject(6, Long.class)))
                .optional();
    }

    boolean isConfirmed(UUID userId) {
        return jdbc.sql("select exists (select 1 from iam.totp_secret where user_id = ? and confirmed_at is not null)")
                .param(userId).query(Boolean.class).single();
    }

    /** Inserts or replaces the user's row; a new enrolment gets a fresh ciphertext. */
    void save(SecondFactor factor) {
        FieldEncryption.Encrypted secret = encryption.encrypt(factor.secret(), context(factor.userId()));
        jdbc.sql("""
                insert into iam.totp_secret (user_id, secret_enc, key_id, confirmed_at, recovery_codes_hash,
                                             last_used_step, created_at)
                values (?, ?, ?, ?, ?, ?, ?)
                on conflict (user_id) do update set secret_enc = excluded.secret_enc, key_id = excluded.key_id,
                    confirmed_at = excluded.confirmed_at, recovery_codes_hash = excluded.recovery_codes_hash,
                    last_used_step = excluded.last_used_step, created_at = excluded.created_at
                """).params(factor.userId(), secret.ciphertext(), secret.keyId(), ts(factor.confirmedAt()),
                        factor.recoveryCodeHashes().toArray(String[]::new), factor.lastUsedStep(),
                        ts(factor.createdAt()))
                .update();
    }

    void delete(UUID userId) {
        jdbc.sql("delete from iam.totp_secret where user_id = ?").param(userId).update();
    }

    /** Authenticated with the ciphertext, so a secret copied to another user's row does not decrypt. */
    private static String context(UUID userId) {
        return "iam.totp_secret:" + userId;
    }

    private static Instant instant(ResultSet rs, int column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static OffsetDateTime ts(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }
}
