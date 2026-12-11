package vn.phsms.identity.internal.session;

/** Why a refresh or an access token was refused. The web layer maps each reason to one problem code. */
public enum SessionRejection {
    /** Unknown, malformed or forged; also a missing token. */
    INVALID,
    /** A genuine access token past its {@code exp}; the client should refresh. */
    EXPIRED,
    /** The session was revoked, timed out, or ended because a used refresh token came back; sign in again. */
    ENDED
}
