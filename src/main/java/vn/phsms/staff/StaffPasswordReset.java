package vn.phsms.staff;

import java.time.Instant;
import java.util.UUID;

/**
 * An Admin gave a staff member a new password. Whoever began to sign in before {@code resetAt} may have used the old
 * one; whoever began later used the new one.
 */
public record StaffPasswordReset(UUID staffMemberId, Instant resetAt) {}
