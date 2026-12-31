package vn.phsms.billing.payos;

import vn.phsms.billing.payos.PayOsClient.LinkStatus;

/** What PayOS reports about a Payment Link, with the sum of the transfers that arrived for it so far in whole VND. */
public record LinkReport(LinkStatus status, long amountReceived) {}
