package vn.phsms.notifications.push;

/** Delivers push notifications to the mobile app on a Customer's device. */
public interface PushSender {

    /**
     * Sends the notification to the device with this push token. Returns false when the token reaches no device and
     * never will, such as after the app was uninstalled. Fails with {@link PushFailedException} when a later attempt
     * may work.
     */
    boolean send(String pushToken, PushMessage message);
}
