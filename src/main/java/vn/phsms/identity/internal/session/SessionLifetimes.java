package vn.phsms.identity.internal.session;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Refresh-session lifetimes per context (FR-AUTH-007, SDS 06 §2.2, Q42): owner 30 days idle / 90 days
 * absolute, staff 30 min idle / 12 h absolute, platform 15 min idle / 8 h absolute.
 */
@ConfigurationProperties("phsms.security.session")
record SessionLifetimes(@DefaultValue("30d") Duration ownerIdle, @DefaultValue("90d") Duration ownerAbsolute,
                        @DefaultValue("30m") Duration staffIdle, @DefaultValue("12h") Duration staffAbsolute,
                        @DefaultValue("15m") Duration platformIdle, @DefaultValue("8h") Duration platformAbsolute) {

    Duration idle(ContextType context) {
        return switch (context) {
            case OWNER -> ownerIdle;
            case STAFF -> staffIdle;
            case PLATFORM -> platformIdle;
        };
    }

    Duration absolute(ContextType context) {
        return switch (context) {
            case OWNER -> ownerAbsolute;
            case STAFF -> staffAbsolute;
            case PLATFORM -> platformAbsolute;
        };
    }
}
