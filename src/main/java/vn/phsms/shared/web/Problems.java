package vn.phsms.shared.web;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.LocaleResolver;

import tools.jackson.databind.json.JsonMapper;

import vn.phsms.shared.RequestIds;

/**
 * Builds RFC 9457 problem bodies with the PHSMS extensions {@code code}, {@code ruleId},
 * {@code requestId} and {@code errors[]} (SDS 04 §2). Title and detail come from the
 * {@code i18n/problems} bundle in vi-VN (default) or en-US. No stack trace or SQL ever appears.
 */
@Component
public class Problems {

    static final String TYPE_PREFIX = "https://phsms.vn/problems/";
    public static final MediaType PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON;

    private final MessageSource messages;
    private final JsonMapper json;
    private final LocaleResolver locales;

    Problems(MessageSource messages, JsonMapper json, LocaleResolver locales) {
        this.messages = messages;
        this.json = json;
        this.locales = locales;
    }

    public ProblemDetail build(int status, String code, String ruleId, List<Map<String, String>> errors) {
        return build(LocaleContextHolder.getLocale(), status, code, ruleId, errors);
    }

    private ProblemDetail build(Locale locale, int status, String code, String ruleId, List<Map<String, String>> errors) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatusCode.valueOf(status));
        problem.setType(URI.create(TYPE_PREFIX + code.toLowerCase(Locale.ROOT).replace('_', '-')));
        problem.setTitle(messages.getMessage("problem." + code + ".title", null, code, locale));
        String detail = messages.getMessage("problem." + code + ".detail", null, null, locale);
        if (detail != null) {
            problem.setDetail(detail);
        }
        problem.setProperty("code", code);
        if (ruleId != null) {
            problem.setProperty("ruleId", ruleId);
        }
        String requestId = RequestIds.current().orElse(null);
        if (requestId != null) {
            // Both places: STD TC-API-014 reads `instance`, the SDS 04 example reads `requestId`.
            problem.setInstance(URI.create("urn:phsms:request:" + requestId));
            problem.setProperty("requestId", requestId);
        }
        if (errors != null && !errors.isEmpty()) {
            problem.setProperty("errors", errors);
        }
        return problem;
    }

    /**
     * Writes a problem from a filter that runs before Spring MVC; the language comes from the same
     * resolver MVC uses, so filters answer in vi-VN by default too.
     */
    public void write(HttpServletRequest request, HttpServletResponse response, int status, String code)
            throws IOException {
        write(response, build(locales.resolveLocale(request), status, code, null, null));
    }

    /** Writes a problem directly, for filters that run before Spring MVC. */
    public void write(HttpServletResponse response, ProblemDetail problem) throws IOException {
        response.setStatus(problem.getStatus());
        response.setContentType(PROBLEM_JSON.toString());
        response.setCharacterEncoding("UTF-8");
        json.writeValue(response.getOutputStream(), problem);
    }
}
