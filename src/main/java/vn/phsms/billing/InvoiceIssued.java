package vn.phsms.billing;

import java.util.UUID;

/** The Invoice of a completed Visit was issued: from now on its Customer and the staff of the Clinic can read it. */
public record InvoiceIssued(UUID invoiceId, UUID customerId, UUID petId, UUID clinicId) {}
