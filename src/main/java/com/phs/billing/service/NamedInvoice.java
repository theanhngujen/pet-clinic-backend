package com.phs.billing.service;

import com.phs.billing.entity.Invoice;
import com.phs.billing.entity.InvoiceLine;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * An Invoice with its lines and the current names of the records it refers to. {@code customerName} is null for a
 * Customer who signed up in the app and has not given it yet.
 */
public record NamedInvoice(
        Invoice invoice, List<InvoiceLine> lines, @Nullable String customerName, String petName, String clinicName) {}
