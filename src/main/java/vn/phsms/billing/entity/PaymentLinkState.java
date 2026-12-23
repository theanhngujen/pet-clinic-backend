package vn.phsms.billing.entity;

/**
 * Whether a Payment Link can still be paid. Once Cancelled it no longer should be, though a transfer may be on its way.
 */
public enum PaymentLinkState {
    OPEN,
    PAID,
    CANCELLED
}
