package vn.phsms.shared.openapi;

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
import vn.phsms.shared.Role;
import vn.phsms.shared.openapi.ErrorCodes.ErrorCode;

/**
 * Describes each status an operation answers, and by which codes it refuses a request: those listed for the endpoint,
 * and those that follow from its access rule and its parameters.
 */
@Component
class DocumentedResponses implements OperationCustomizer {

    /** The name of the security scheme of the access token. */
    static final String ACCESS_TOKEN = "accessToken";

    private static final Map<String, String> SUCCESSES = Map.of(
            "200", "The request succeeded.",
            "201", "The record was created.",
            "204", "The request succeeded, and the response has no body.");

    private static final Pattern ROLE = Pattern.compile("'(\\w+)'");

    private final ErrorCodes errorCodes = ErrorCodes.read();

    @Override
    public Operation customize(Operation operation, HandlerMethod handlerMethod) {
        var accessRule = accessRuleOf(handlerMethod);
        if (accessRule != null) {
            operation.addSecurityItem(new SecurityRequirement().addList(ACCESS_TOKEN));
        }
        var responses = operation.getResponses();
        SUCCESSES.forEach((status, description) -> {
            if (responses.get(status) != null) {
                responses.get(status).setDescription(description);
            }
        });
        refusalsOf(handlerMethod, accessRule)
                .forEach((status, codes) ->
                        responses.addApiResponse(String.valueOf(status.value()), refusal(codes, accessRule)));
        return operation;
    }

    private Map<HttpStatus, List<ErrorCode>> refusalsOf(HandlerMethod handlerMethod, @Nullable String accessRule) {
        var names = new LinkedHashSet<>(namesFollowingFrom(handlerMethod.getMethodParameters()));
        if (accessRule != null) {
            names.add("unauthenticated");
            if (!rolesIn(accessRule).isEmpty()) {
                names.add("access-denied");
            }
        }
        names.addAll(listedFor(handlerMethod));
        names.add("internal-error");
        return names.stream()
                .map(errorCodes::get)
                .collect(Collectors.groupingBy(ErrorCode::status, TreeMap::new, Collectors.toList()));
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

    private static ApiResponse refusal(List<ErrorCode> codes, @Nullable String accessRule) {
        var descriptions = codes.stream()
                .map(code -> "`" + code.name() + "`: " + meaningOf(code, accessRule))
                .toList();
        return new ApiResponse()
                .description(
                        descriptions.size() == 1
                                ? descriptions.getFirst()
                                : descriptions.stream().collect(Collectors.joining("\n- ", "- ", "")))
                .content(ProblemSchema.contentWith(codes.getFirst()));
    }

    /** Names the roles that may call the endpoint, so whoever tries it out knows whom to sign in as. */
    private static String meaningOf(ErrorCode code, @Nullable String accessRule) {
        return accessRule != null && code.name().equals("access-denied")
                ? "Only " + String.join(", ", rolesIn(accessRule)) + " may call this."
                : code.meaning();
    }

    /** The {@link PreAuthorize} expression of the endpoint or its controller, or null when it is open to everyone. */
    private static @Nullable String accessRuleOf(HandlerMethod handlerMethod) {
        var rule = handlerMethod.getMethodAnnotation(PreAuthorize.class);
        if (rule == null) {
            rule = AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getBeanType(), PreAuthorize.class);
        }
        return rule == null ? null : rule.value();
    }

    /** The roles a {@link PreAuthorize} expression lets in, in the order {@link Role} declares them. */
    private static List<String> rolesIn(String accessRule) {
        return ROLE.matcher(accessRule)
                .results()
                .map(role -> Role.valueOf(role.group(1)))
                .sorted()
                .map(Role::name)
                .toList();
    }
}
