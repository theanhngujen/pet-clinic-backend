package vn.phsms.billing.payos;

/**
 * The amount in whole VND that PayOS confirmed for the Payment Link with this order code: of one transfer, or of all
 * that arrived for it.
 */
public record ConfirmedTransfer(long orderCode, long amount) {}
