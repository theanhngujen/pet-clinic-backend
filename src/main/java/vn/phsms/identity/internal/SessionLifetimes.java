package vn.phsms.identity.internal;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Refresh-session lifetimes per context (FR-AUTH-007, SDS 06 §2.2, PROPOSED values, OD-14):
 * staff 30 min idle / 12 h absolute, owner 30 days idle / 90 days absolute.
 */
@ConfigurationProperties("phsms.security.session")
record SessionLifetimes(@DefaultValue("30d") Duration ownerIdle, @DefaultValue("90d") Duration ownerAbsolute,
                        @DefaultValue("30m") Duration staffIdle, @DefaultValue("12h") Duration staffAbsolute) {

    Duration idle(Sessions.ContextType context) {
        return context == Sessions.ContextType.OWNER ? ownerIdle : staffIdle;
    }

    Duration absolute(Sessions.ContextType context) {
        return context == Sessions.ContextType.OWNER ? ownerAbsolute : staffAbsolute;
    }
}
