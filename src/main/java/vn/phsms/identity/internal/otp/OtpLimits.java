package vn.phsms.identity.internal.otp;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** OTP send limits per destination and per IP (SDS 06 §9, PROPOSED values). */
@ConfigurationProperties("phsms.security.otp")
public record OtpLimits(@DefaultValue("5") int perDestinationPerHour, @DefaultValue("20") int perIpPerHour) {
}
