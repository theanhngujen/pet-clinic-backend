package com.phs.support;

import com.phs.support.fakes.FakeFirebaseTokenVerifier;
import com.phs.support.fakes.FakePayOs;
import com.phs.support.fakes.FakePushSender;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** The four fakes allowed at the system boundary: the clock, PayOS, the Firebase token verifier and the push sender. */
@TestConfiguration(proxyBeanMethods = false)
class ApiTestConfiguration {

    @Bean
    @Primary
    MutableClock testClock() {
        return new MutableClock(ApiTest.DEFAULT_NOW);
    }

    @Bean
    @Primary
    FakePayOs fakePayOs() {
        return new FakePayOs(ApiTest.PAYOS_CHECKSUM_KEY);
    }

    @Bean
    @Primary
    FakeFirebaseTokenVerifier fakeFirebaseTokenVerifier() {
        return new FakeFirebaseTokenVerifier();
    }

    @Bean
    @Primary
    FakePushSender fakePushSender() {
        return new FakePushSender();
    }
}
