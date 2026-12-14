package vn.phsms.identity.internal.user;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import vn.phsms.identity.internal.user.UserAccount.Contact;
import vn.phsms.identity.internal.user.UserAccount.Profile;
import vn.phsms.identity.internal.user.UserAccount.Status;
import vn.phsms.shared.ConflictException;

/**
 * Persistence of {@link UserAccount} in {@code iam.user_account}, {@code iam.credential} and {@code iam.user_contact}
 * (Q10). Every load locks the user row, so a loaded account can be changed and saved without a lost update.
 */
@Component
class UserAccounts {

    private final JdbcClient jdbc;

    UserAccounts(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * The active user whose verified, active phone or email is {@code identifier}; emails match in any case. The
     * parameter is cast to {@code citext}: compared with a {@code text} parameter, the column would match by case.
     */
    Optional<UserAccount> findActiveByIdentifier(String identifier) {
        return jdbc.sql("""
                select u.id from iam.user_contact c join iam.user_account u on u.id = c.user_id
                where c.value = cast(? as citext) and c.verified_at is not null and c.active and u.status = 'ACTIVE'
                for update of u
                """).param(identifier).query(UUID.class).optional().flatMap(this::load);
    }

    /** The newest pending user that registered this phone and has not verified it yet. */
    Optional<UserAccount> findPendingByPhone(String phone) {
        return jdbc.sql("""
                select u.id from iam.user_account u join iam.user_contact c on c.user_id = u.id
                where u.status = 'PENDING_VERIFICATION' and c.type = 'PHONE' and c.value = ? and c.active
                  and c.verified_at is null
                order by u.created_at desc limit 1
                for update of u
                """).param(phone).query(UUID.class).optional().flatMap(this::load);
    }

    /** The user, locked for update. */
    Optional<UserAccount> findById(UUID userId) {
        return load(userId);
    }

    Optional<UserAccount> findByContact(UUID contactId) {
        return jdbc.sql("select user_id from iam.user_contact where id = ?").param(contactId).query(UUID.class)
                .optional().flatMap(this::load);
    }

    /** FR-AUTH-001 AC2: a user who is not closed holds this phone as verified. */
    boolean phoneVerifiedByOpenUser(String phone) {
        return jdbc.sql("""
                select exists (select 1 from iam.user_contact c join iam.user_account u on u.id = c.user_id
                               where c.type = 'PHONE' and c.value = ? and c.verified_at is not null and c.active
                                 and u.status <> 'CLOSED')
                """).param(phone).query(Boolean.class).single();
    }

    /** BR-DAT-012: another contact with the same type and value is verified and active; no automatic merge. */
    boolean verifiedElsewhere(UUID contactId) {
        return jdbc.sql("""
                select exists (select 1 from iam.user_contact mine
                               join iam.user_contact other on other.type = mine.type and other.value = mine.value
                               where mine.id = ? and other.id <> mine.id and other.verified_at is not null and other.active)
                """).param(contactId).query(Boolean.class).single();
    }

    /**
     * Writes the account, its credential and its contacts. When another user verified the same contact first, the
     * unique index decides and this throws {@code ConflictException("DUPLICATE")}: PostgreSQL has aborted the
     * transaction, so the caller cannot carry on.
     */
    void save(UserAccount account, Instant now) {
        jdbc.sql("""
                insert into iam.user_account (id, status, display_name, locale, privacy_notice_version, failed_login_count,
                                              locked_until, created_at, updated_at)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?)
                on conflict (id) do update set status = excluded.status, display_name = excluded.display_name,
                    locale = excluded.locale, privacy_notice_version = excluded.privacy_notice_version,
                    failed_login_count = excluded.failed_login_count, locked_until = excluded.locked_until,
                    updated_at = excluded.updated_at, version = iam.user_account.version + 1
                """).params(account.id(), account.status().name(), account.profile().displayName(),
                        account.profile().locale(), account.profile().privacyNoticeVersion(), account.failedSignIns(),
                        ts(account.lockedUntil()), ts(account.createdAt()), ts(now))
                .update();
        jdbc.sql("""
                insert into iam.credential (user_id, password_hash, changed_at) values (?, ?, ?)
                on conflict (user_id) do update set password_hash = excluded.password_hash,
                    changed_at = excluded.changed_at
                where (iam.credential.password_hash, iam.credential.changed_at)
                      is distinct from (excluded.password_hash, excluded.changed_at)
                """).params(account.id(), account.passwordHash(), ts(account.passwordChangedAt())).update();
        try {
            for (Contact c : account.contacts()) {
                jdbc.sql("""
                        insert into iam.user_contact (id, user_id, type, value, "primary", verified_at, active, created_at)
                        values (?, ?, ?, ?, ?, ?, ?, ?)
                        on conflict (id) do update set verified_at = excluded.verified_at, active = excluded.active
                        where (iam.user_contact.verified_at, iam.user_contact.active)
                              is distinct from (excluded.verified_at, excluded.active)
                        """).params(c.id(), account.id(), c.type(), c.value(), c.primary(), ts(c.verifiedAt()),
                                c.active(), ts(c.createdAt()))
                        .update();
            }
        } catch (DuplicateKeyException e) {
            throw new ConflictException("DUPLICATE");
        }
    }

    private Optional<UserAccount> load(UUID userId) {
        record Row(Status status, Profile profile, int failures, Instant lockedUntil, Instant createdAt,
                   String passwordHash, Instant passwordChangedAt) {
        }
        return jdbc.sql("""
                select u.status, u.display_name, u.locale, u.privacy_notice_version, u.failed_login_count, u.locked_until,
                       u.created_at, cr.password_hash, cr.changed_at
                from iam.user_account u join iam.credential cr on cr.user_id = u.id
                where u.id = ?
                for update of u
                """).param(userId).query((rs, n) -> new Row(Status.valueOf(rs.getString(1)),
                        new Profile(rs.getString(2), rs.getString(3), rs.getString(4)), rs.getInt(5), instant(rs, 6),
                        instant(rs, 7), rs.getString(8), instant(rs, 9)))
                .optional()
                .map(row -> new UserAccount(userId, row.status(), row.profile(), row.passwordHash(),
                        row.passwordChangedAt(), row.failures(), row.lockedUntil(), contactsOf(userId), row.createdAt()));
    }

    private List<Contact> contactsOf(UUID userId) {
        return jdbc.sql("""
                select id, type, value, "primary", verified_at, active, created_at from iam.user_contact
                where user_id = ? order by created_at, id
                """).param(userId).query((rs, n) -> new Contact(rs.getObject(1, UUID.class), rs.getString(2),
                        rs.getString(3), rs.getBoolean(4), instant(rs, 5), rs.getBoolean(6), instant(rs, 7)))
                .list();
    }

    private static Instant instant(ResultSet rs, int column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static OffsetDateTime ts(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }
}
