package vn.phsms.identity.internal;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import vn.phsms.identity.internal.otp.OtpLimits;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(OtpLimits.class)
class IdentityConfiguration {

    /** Argon2id, m = 19 MiB, t = 2, p = 1 (SDS 06 §2.1, NFR-SEC-01). */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new Argon2PasswordEncoder(16, 32, 1, 19 * 1024, 2);
    }
}
