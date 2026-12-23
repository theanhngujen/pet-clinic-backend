package vn.phsms.support.fakes;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import vn.phsms.auth.firebase.FirebaseTokenVerifier;
import vn.phsms.shared.ExternalCall;

/**
 * The Firebase ID token verifier fake: it accepts only tokens it issued with {@link #issueToken(String)}, each for the
 * phone number the test chose, as if the Customer had verified that number by OTP in the mobile app.
 */
public final class FakeFirebaseTokenVerifier implements FirebaseTokenVerifier {

    private final Map<String, String> phoneNumbersByToken = new ConcurrentHashMap<>();

    /** A Firebase ID token that verifies as proof that its holder owns this phone number, given in E.164 form. */
    public String issueToken(String phoneNumber) {
        var token = "firebase-id-token-" + UUID.randomUUID();
        phoneNumbersByToken.put(token, phoneNumber);
        return token;
    }

    @Override
    public Optional<String> verifiedPhoneNumber(String idToken) {
        ExternalCall.refuseInsideTransaction();
        return Optional.ofNullable(phoneNumbersByToken.get(idToken));
    }

    public void reset() {
        phoneNumbersByToken.clear();
    }
}
