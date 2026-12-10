package vn.phsms.shared;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class SharedConfiguration {

    /** All time comes from this clock (SDS 05 §2); tests replace it. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
