package vn.phsms.catalog;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/** Requests to the catalog endpoints that several tests share, also those of modules that build on the catalog. */
public final class CatalogApi {

    static final String SERVICE_CATEGORIES = "/api/v1/service-categories";
    static final String SERVICE_CATEGORY = SERVICE_CATEGORIES + "/{id}";

    static final String DEACTIVATE_SERVICE_CATEGORY = SERVICE_CATEGORY + "/deactivate";

    private CatalogApi() {}

    /** A uniquely named Service Category, since the test database is shared and never reset. */
    public static String uniqueServiceCategoryName() {
        return "Service Category " + UUID.randomUUID();
    }

    static ResponseSpec requestCreateServiceCategory(RestTestClient client, String name) {
        return client.post()
                .uri(SERVICE_CATEGORIES)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", name))
                .exchange();
    }

    /** Creates a Service Category, failing the test if it is refused. */
    public static CreatedServiceCategory createServiceCategory(RestTestClient admin, String name) {
        return requestCreateServiceCategory(admin, name)
                .expectStatus()
                .isCreated()
                .returnResult(CreatedServiceCategory.class)
                .getResponseBody();
    }

    public static ResponseSpec requestRenameServiceCategory(RestTestClient client, UUID id, String name, long version) {
        return client.put()
                .uri(SERVICE_CATEGORY, id)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", name, "version", version))
                .exchange();
    }

    public static ResponseSpec requestDeactivateServiceCategory(RestTestClient client, UUID id) {
        return client.post().uri(DEACTIVATE_SERVICE_CATEGORY, id).exchange();
    }

    /** The parts of a Service Category the tests need. */
    public record CreatedServiceCategory(UUID id, long version) {}
}
