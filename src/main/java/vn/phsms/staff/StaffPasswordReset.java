package vn.phsms.staff;

import java.time.Instant;
import java.util.UUID;

/**
 * A staff member has a new password: an Admin gave it to them, they chose it, or it is the recovery password of an
 * Admin. Whoever began to sign in before {@code resetAt} may have used the old one; whoever began later used the new
 * one.
 */
public record StaffPasswordReset(UUID staffMemberId, Instant resetAt) {}
