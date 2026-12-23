package vn.phsms.support.fakes;

import vn.phsms.shared.ExternalCall;

/**
 * Placeholder for the PayOS fake: payment-link creation, plus a helper that sends signed webhooks to the API. It will
 * implement the billing module's PayOS client interface once that interface exists, and each call to it then starts
 * with {@link ExternalCall#refuseInsideTransaction}.
 */
public final class FakePayOs {

    public void reset() {
        // Nothing recorded yet.
    }
}
