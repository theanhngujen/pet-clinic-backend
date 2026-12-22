package vn.phsms.billing.entity;

/** Whether the Customer has paid. An Invoice is changed only while it is Unpaid, and refunded only once Paid. */
public enum InvoiceState {
    UNPAID,
    PAID,
    REFUNDED
}
