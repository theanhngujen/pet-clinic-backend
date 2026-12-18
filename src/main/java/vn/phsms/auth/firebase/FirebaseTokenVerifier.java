package vn.phsms.auth.firebase;

import java.util.Optional;

/**
 * Checks a Firebase ID token the mobile app obtained by verifying a phone number with Firebase Phone Auth. The API never
 * sends OTPs itself (ADR 0001); a valid token is its proof that the holder owns the phone number.
 */
public interface FirebaseTokenVerifier {

    /**
     * The phone number, in E.164 form, that this token proves its holder verified; empty when the token is not a valid
     * Firebase ID token of this project or carries no phone number.
     */
    Optional<String> verifiedPhoneNumber(String idToken);
}
