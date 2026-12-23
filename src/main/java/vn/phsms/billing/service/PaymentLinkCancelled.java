package vn.phsms.billing.service;

/** The Payment Link with this order code may not be paid any more, which PayOS has yet to be told. */
record PaymentLinkCancelled(long orderCode) {}
