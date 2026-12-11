package vn.phsms.identity.internal.user;

import java.time.Duration;

/**
 * A lock this attempt started on a real user (FR-AUTH-003 AC2). {@code notifyPhone} is the user's verified phone
 * on the first lock of a streak only, so relocks cannot be used to send SMS to the owner at will (THR-12); it is
 * null on relocks and when the user has no verified phone.
 */
public record NewLock(Duration duration, String notifyPhone) {
}
