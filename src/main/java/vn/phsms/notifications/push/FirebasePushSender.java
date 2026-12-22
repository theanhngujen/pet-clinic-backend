package vn.phsms.notifications.push;

import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.Notification;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Sends push notifications through Firebase Cloud Messaging. */
@Component
class FirebasePushSender implements PushSender {

    /**
     * The errors that mean the push token itself is of no use: it expired or its app was uninstalled, it was never one,
     * or it belongs to another Firebase project. The rest of the request is ours and always valid.
     */
    private static final Set<MessagingErrorCode> UNUSABLE_PUSH_TOKEN = Set.of(
            MessagingErrorCode.UNREGISTERED,
            MessagingErrorCode.INVALID_ARGUMENT,
            MessagingErrorCode.SENDER_ID_MISMATCH);

    private final FirebaseMessaging firebase;

    FirebasePushSender(FirebaseMessaging firebase) {
        this.firebase = firebase;
    }

    /**
     * The SDK deprecates {@code setToken} for {@code setFid}, but only the token field takes both the registration
     * tokens of apps today and the Firebase Installation IDs that are to replace them.
     */
    @Override
    @SuppressWarnings("deprecation")
    public boolean send(String pushToken, PushMessage message) {
        var notification = Notification.builder()
                .setTitle(message.title())
                .setBody(message.body())
                .build();
        try {
            firebase.send(Message.builder()
                    .setToken(pushToken)
                    .setNotification(notification)
                    .build());
            return true;
        } catch (FirebaseMessagingException e) {
            var error = e.getMessagingErrorCode();
            if (error != null && UNUSABLE_PUSH_TOKEN.contains(error)) {
                return false;
            }
            throw new PushFailedException("Firebase did not take the notification: " + e.getErrorCode(), e);
        }
    }
}
