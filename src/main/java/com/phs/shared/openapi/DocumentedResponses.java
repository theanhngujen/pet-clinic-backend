package com.phs.shared.openapi;

import com.phs.shared.openapi.ErrorCodes.ErrorCode;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.core.MethodParameter;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.method.HandlerMethod;

/**
 * Documents each status an operation answers, without a description. Those of its refusals follow from the codes listed
 * for the endpoint, its access rule and its parameters; the body of each has an example with the first of its codes.
 */
@Component
class DocumentedResponses implements OperationCustomizer {

    /** The name of the security scheme of the access token. */
    static final String ACCESS_TOKEN = "accessToken";

    /** Empty rather than left out, since OpenAPI requires a description of every response. */
    private static final String NO_DESCRIPTION = "";

    private static final Pattern ROLE = Pattern.compile("'\\w+'");

    private final ErrorCodes errorCodes = ErrorCodes.read();

    @Override
    public Operation customize(Operation operation, HandlerMethod handlerMethod) {
        var accessRule = accessRuleOf(handlerMethod);
        if (accessRule != null) {
            operation.addSecurityItem(new SecurityRequirement().addList(ACCESS_TOKEN));
        }
        var responses = operation.getResponses();
        responses.values().forEach(response -> response.setDescription(NO_DESCRIPTION));
        refusalsOf(handlerMethod, accessRule)
                .forEach((status, code) -> responses.addApiResponse(String.valueOf(status.value()), refusal(code)));
        return operation;
    }

    /** The first code of each status the endpoint refuses a request with. */
    private Map<HttpStatus, ErrorCode> refusalsOf(HandlerMethod handlerMethod, @Nullable String accessRule) {
        var names = new LinkedHashSet<>(namesFollowingFrom(handlerMethod.getMethodParameters()));
        if (accessRule != null) {
            names.add("unauthenticated");
            if (ROLE.matcher(accessRule).find()) {
                names.add("access-denied");
            }
        }
        names.addAll(listedFor(handlerMethod));
        names.add("internal-error");
        return names.stream()
                .map(errorCodes::get)
                .collect(
                        Collectors.toMap(ErrorCode::status, Function.identity(), (first, next) -> first, TreeMap::new));
    }

    private static List<String> namesFollowingFrom(MethodParameter... parameters) {
        var names = new ArrayList<String>();
        for (var parameter : parameters) {
            if (parameter.hasParameterAnnotation(RequestBody.class)) {
                if (parameter.hasParameterAnnotation(Valid.class)) {
                    names.add("validation-failed");
                }
                names.add("malformed-request");
                if (carriesVersion(parameter.getParameterType())) {
                    names.add("concurrent-modification");
                }
            }
        }
        // After those of the body, whose example shows the field errors.
        if (Arrays.stream(parameters)
                .anyMatch(parameter -> parameter.hasParameterAnnotation(PathVariable.class)
                        || parameter.hasParameterAnnotation(RequestParam.class))) {
            names.add("invalid-request");
        }
        return names;
    }

    /** Whether the body of an edit carries the version the client last read. */
    private static boolean carriesVersion(Class<?> body) {
        return body.isRecord()
                && Arrays.stream(body.getRecordComponents())
                        .anyMatch(component -> component.getName().equals("version"));
    }

    private Collection<String> listedFor(HandlerMethod handlerMethod) {
        var controller = AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getBeanType(), RequestMapping.class);
        var method = AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getMethod(), RequestMapping.class);
        if (method == null) {
            return List.of();
        }
        return errorCodes.listedFor(method.method()[0].name(), pathOf(controller) + pathOf(method));
    }

    private static String pathOf(@Nullable RequestMapping mapping) {
        return mapping == null || mapping.path().length == 0 ? "" : mapping.path()[0];
    }

    private static ApiResponse refusal(ErrorCode code) {
        return new ApiResponse().description(NO_DESCRIPTION).content(ProblemSchema.contentWith(code));
    }

    /** The {@link PreAuthorize} expression of the endpoint or its controller, or null when it is open to everyone. */
    private static @Nullable String accessRuleOf(HandlerMethod handlerMethod) {
        var rule = handlerMethod.getMethodAnnotation(PreAuthorize.class);
        if (rule == null) {
            rule = AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getBeanType(), PreAuthorize.class);
        }
        return rule == null ? null : rule.value();
    }
}
