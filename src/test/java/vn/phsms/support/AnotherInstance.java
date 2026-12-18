package vn.phsms.support;

import java.util.ArrayList;
import java.util.Map;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.PhsmsApplication;

/**
 * A second running instance of the application on the same test database, for behaviour that only shows across a
 * restart. Close it at the end of the test.
 */
public final class AnotherInstance implements AutoCloseable {

    private final ConfigurableApplicationContext context;
    private final RestTestClient api;

    private AnotherInstance(ConfigurableApplicationContext context) {
        this.context = context;
        var port = context.getEnvironment().getRequiredProperty("local.server.port");
        this.api = RestTestClient.bindToServer()
                .baseUrl("http://localhost:" + port)
                .build();
    }

    /** Starts the application with the shared test environment plus the given settings, which win over it. */
    static AnotherInstance start(Map<String, String> environment, Map<String, String> settings) {
        var args = new ArrayList<String>();
        environment.forEach((name, value) -> args.add("--" + name + "=" + value));
        settings.forEach((name, value) -> args.add("--" + name + "=" + value));
        args.add("--server.port=0");
        args.add("--management.server.port=0");
        return new AnotherInstance(
                new SpringApplicationBuilder(PhsmsApplication.class).run(args.toArray(String[]::new)));
    }

    public RestTestClient api() {
        return api;
    }

    @Override
    public void close() {
        context.close();
    }
}
