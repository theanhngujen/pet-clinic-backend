package vn.phsms.customers;

import java.time.Instant;
import java.util.UUID;

/**
 * A Customer Account was closed at this time, because its Customer no longer has the phone number it was opened with.
 * It never opens again: the Customer gets another one when they sign in with their new number.
 */
public record CustomerAccountClosed(UUID customerAccountId, UUID customerId, Instant closedAt) {}
