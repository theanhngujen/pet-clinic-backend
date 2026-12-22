package vn.phsms.notifications.push;

/** A push notification could not be sent right now, for a reason that is not the device's; a later attempt may work. */
public class PushFailedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public PushFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
