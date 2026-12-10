package vn.phsms.shared.web;

import java.util.List;
import java.util.Locale;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

/** Messages in vi-VN (default) and en-US, chosen by {@code Accept-Language} (NFR-LOC-01). */
@Configuration(proxyBeanMethods = false)
class LocaleConfiguration {

    static final Locale VI_VN = Locale.forLanguageTag("vi-VN");

    @Bean
    LocaleResolver localeResolver() {
        AcceptHeaderLocaleResolver resolver = new AcceptHeaderLocaleResolver();
        // Bare languages too: the resolver only matches "en" against supported locales without a country.
        resolver.setSupportedLocales(List.of(VI_VN, Locale.forLanguageTag("vi"), Locale.US, Locale.ENGLISH));
        resolver.setDefaultLocale(VI_VN);
        return resolver;
    }
}
