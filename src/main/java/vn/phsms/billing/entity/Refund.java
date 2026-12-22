package vn.phsms.billing.entity;

import java.time.Instant;

/** The record that the money of a paid Invoice was returned in full, outside the system: why, how and when. */
public record Refund(String reason, PaymentMethod method, Instant refundedAt) {}
