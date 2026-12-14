package vn.phsms.identity.internal.user;

import java.util.UUID;

/** A verified, active phone or email of an active user, through which the password can be reset (FR-AUTH-005). */
public record RecoveryContact(UUID userId, UUID contactId, String address) {
}
