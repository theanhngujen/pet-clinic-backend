package com.phs.billing.payos;

import com.phs.billing.payos.PayOsClient.LinkStatus;

/** What PayOS reports about a Payment Link, with the sum of the transfers that arrived for it so far in whole VND. */
public record LinkReport(LinkStatus status, long amountReceived) {}
