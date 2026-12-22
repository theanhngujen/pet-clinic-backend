package vn.phsms.notifications.push;

/** The text of a push notification, in the language of the Customer it is for. */
public record PushMessage(String title, String body) {}
