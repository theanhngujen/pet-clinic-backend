package vn.phsms.identity.internal.session;

/** The client a session is started from, kept for the owner's session list (FR-AUTH-007). */
public record ClientDetails(String ipHash, String userAgent) {
}
