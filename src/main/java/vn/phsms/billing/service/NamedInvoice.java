package vn.phsms.billing.service;

import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.phsms.billing.entity.Invoice;
import vn.phsms.billing.entity.InvoiceLine;

/**
 * An Invoice with its lines and the current names of the records it refers to. {@code customerName} is null for a
 * Customer who signed up in the app and has not given it yet.
 */
public record NamedInvoice(
        Invoice invoice, List<InvoiceLine> lines, @Nullable String customerName, String petName, String clinicName) {}
