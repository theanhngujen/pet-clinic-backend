package vn.phsms.identity.internal.user;

/** Who registers (FR-AUTH-001): {@code email} may be null; the password is the plain text, hashed inside. */
public record NewUser(String displayName, String phone, String email, String password, String privacyNoticeVersion,
                      String locale) {
}
