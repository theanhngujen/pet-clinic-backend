package vn.phsms.shared.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Contract operations are served under the server base path {@code /api/v1} (SDS 04 §1). */
@Configuration(proxyBeanMethods = false)
class ApiPathConfiguration implements WebMvcConfigurer {

    static final String API_PREFIX = "/api/v1";

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        // Controllers live in their modules and implement a generated interface from vn.phsms.api.
        configurer.addPathPrefix(API_PREFIX, type -> java.util.Arrays.stream(type.getInterfaces())
                .anyMatch(i -> i.getPackageName().equals("vn.phsms.api")));
    }
}
