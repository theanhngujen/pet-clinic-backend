package vn.phsms.clinics;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/** Requests to the Clinic endpoints that several tests share. */
final class ClinicsApi {

    static final String CLINICS = "/api/v1/clinics";
    static final String CLINIC = CLINICS + "/{id}";
    static final String DEACTIVATE_CLINIC = CLINIC + "/deactivate";

    private ClinicsApi() {}

    /** A uniquely named Clinic, since the test database is shared and never reset. */
    static String uniqueClinicName() {
        return "Clinic " + UUID.randomUUID();
    }

    static ResponseSpec requestCreateClinic(RestTestClient client, String name) {
        return client.post()
                .uri(CLINICS)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", name, "address", "1 Tran Hung Dao, Hoan Kiem, Ha Noi", "phone", "024 3825 0000"))
                .exchange();
    }

    /** Creates a Clinic, failing the test if it is refused. */
    static CreatedClinic createClinic(RestTestClient admin, String name) {
        return requestCreateClinic(admin, name)
                .expectStatus()
                .isCreated()
                .returnResult(CreatedClinic.class)
                .getResponseBody();
    }

    static ResponseSpec requestEditClinic(RestTestClient client, UUID clinicId, String name, long version) {
        return client.put()
                .uri(CLINIC, clinicId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "name",
                        name,
                        "address",
                        "1 Tran Hung Dao, Hoan Kiem, Ha Noi",
                        "phone",
                        "024 3825 0000",
                        "version",
                        version))
                .exchange();
    }

    static ResponseSpec requestDeactivateClinic(RestTestClient client, UUID clinicId) {
        return client.post().uri(DEACTIVATE_CLINIC, clinicId).exchange();
    }

    /** The parts of a Clinic the tests need. */
    record CreatedClinic(UUID id, long version) {}
}
