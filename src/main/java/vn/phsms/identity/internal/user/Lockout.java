package vn.phsms.identity.internal.user;

import java.time.Duration;

/**
 * Progressive sign-in lockout (FR-AUTH-003 AC2, SDS 06 §2.1): from the N-th consecutive failure on, each
 * failure locks for 1, 2, 4 … minutes, at most 60. N = 5 (PROPOSED). Shared by real accounts and unknown
 * identifiers so both answer alike (AC3) and the per-identifier limit of SDS 06 §9 holds for both.
 */
final class Lockout {

    static final int LOCK_AFTER_FAILURES = 5;
    static final Duration MAX_LOCK = Duration.ofMinutes(60);

    private Lockout() {
    }

    /** Lock that the {@code failures}-th consecutive failure starts, or null below N. */
    static Duration after(int failures) {
        if (failures < LOCK_AFTER_FAILURES) {
            return null;
        }
        Duration lock = Duration.ofMinutes(1L << Math.min(failures - LOCK_AFTER_FAILURES, 6));
        return lock.compareTo(MAX_LOCK) > 0 ? MAX_LOCK : lock;
    }
}
