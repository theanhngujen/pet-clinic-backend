package vn.phsms.staff.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import vn.phsms.shared.Pepper;

/**
 * Hashes passwords with the pepper from configuration: the password is first keyed with HMAC-SHA256 under the pepper,
 * then hashed with salted BCrypt. A stolen database alone is not enough to guess passwords offline, and the HMAC keeps
 * the BCrypt input under its 72-byte limit whatever the password's length.
 */
@Component
class PepperedPasswordEncoder implements PasswordEncoder {

    private final Pepper pepper;
    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();

    PepperedPasswordEncoder(Pepper pepper) {
        this.pepper = pepper;
    }

    @Override
    public String encode(CharSequence rawPassword) {
        return bcrypt.encode(pepper.hash(rawPassword));
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        return bcrypt.matches(pepper.hash(rawPassword), encodedPassword);
    }
}
