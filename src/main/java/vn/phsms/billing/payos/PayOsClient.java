package vn.phsms.billing.payos;

/**
 * The Payment Links at PayOS, each named by the order code we gave it. Every method asks PayOS, so call it with no
 * transaction open; it fails with payos-unavailable when PayOS does not answer or refuses.
 */
public interface PayOsClient {

    /**
     * Creates an open Payment Link for a transfer of this amount in whole VND, under an order code never used before.
     */
    CreatedLink create(long orderCode, long amount);

    LinkReport reportOn(long orderCode);

    /** Makes sure this link, which was created, cannot be paid any more. Does nothing when it was paid or cancelled. */
    void cancel(long orderCode);

    /** What can still happen to a Payment Link. */
    enum LinkStatus {
        /** It waits for the transfer. */
        OPEN,
        /** The bank is still transferring the money. */
        TRANSFERRING,
        /** Money arrived, the whole amount or not, whether or not a webhook told us. */
        RECEIVED,
        /** No money arrived and nobody can pay it any more, such as after the Customer cancelled the checkout page. */
        CLOSED
    }
}
