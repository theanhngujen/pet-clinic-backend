package vn.phsms.support.fakes;

/**
 * Placeholder for the push sender fake, which will record sent notifications so tests can assert on them. It will
 * implement the notifications module's push sender interface once that interface exists.
 */
public final class FakePushSender {

    public void reset() {
        // Nothing recorded yet.
    }
}
