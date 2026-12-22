package vn.phsms.billing.entity;

/** What Customer Service Staff take off an Invoice, in whole VND, and why. */
public record ManualDiscount(long amount, String reason) {}
