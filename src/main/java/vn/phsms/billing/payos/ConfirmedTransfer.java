package vn.phsms.billing.payos;

/** A transfer of this amount in whole VND that arrived for the Payment Link with this order code. */
public record ConfirmedTransfer(long orderCode, long amount) {}
