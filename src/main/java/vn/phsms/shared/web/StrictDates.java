package vn.phsms.shared.web;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoField;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Reads the dates of a request, in its path, query and body, only as {@code yyyy-mm-dd}, whatever the client's
 * language. The year has exactly four digits: Java also reads years up to 999999999, which PostgreSQL cannot store.
 */
@Configuration(proxyBeanMethods = false)
class StrictDates implements WebMvcConfigurer {

    static final DateTimeFormatter DATE = new DateTimeFormatterBuilder()
            .appendValue(ChronoField.YEAR, 4)
            .appendLiteral('-')
            .appendValue(ChronoField.MONTH_OF_YEAR, 2)
            .appendLiteral('-')
            .appendValue(ChronoField.DAY_OF_MONTH, 2)
            .toFormatter()
            .withResolverStyle(ResolverStyle.STRICT);

    /** A local date and time without an offset, such as {@code 2026-12-20T09:00}. */
    static final DateTimeFormatter DATE_TIME = new DateTimeFormatterBuilder()
            .append(DATE)
            .appendLiteral('T')
            .append(DateTimeFormatter.ISO_LOCAL_TIME)
            .toFormatter()
            .withResolverStyle(ResolverStyle.STRICT);

    /**
     * Covers paths and queries; {@link StrictRequestBodies} covers bodies. These are converters because a Spring date
     * formatter falls back to reading any ISO date, with a year of any length.
     */
    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addConverter(String.class, LocalDate.class, text -> LocalDate.parse(text, DATE));
        registry.addConverter(String.class, LocalDateTime.class, text -> LocalDateTime.parse(text, DATE_TIME));
    }
}
