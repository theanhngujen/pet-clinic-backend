package vn.phsms.clinics;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.clinics.ClinicsApi.CLINIC;
import static vn.phsms.clinics.ClinicsApi.CLINICS;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.requestDeactivateClinic;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import vn.phsms.support.ApiTest;

class DeactivateClinicTest extends ApiTest {

    @Test
    void deactivated_clinic_stays_readable_and_is_flagged_inactive() {
        // given
        var admin = asFirstAdmin();
        var name = uniqueClinicName();
        var clinic = createClinic(admin, name);

        // when
        var response = requestDeactivateClinic(admin, clinic.id());

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.active").isEqualTo(false);
        admin.get()
                .uri(CLINIC, clinic.id())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo(name)
                .jsonPath("$.active")
                .isEqualTo(false);
    }

    @Test
    void deactivated_clinic_is_still_listed_as_inactive() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());

        // when
        var response = requestDeactivateClinic(admin, clinic.id());

        // then
        response.expectStatus().isOk();
        var listed = admin.get()
                .uri(CLINICS)
                .exchange()
                .expectStatus()
                .isOk()
                .returnResult(new ParameterizedTypeReference<List<ListedClinic>>() {})
                .getResponseBody();
        assertThat(listed).contains(new ListedClinic(clinic.id().toString(), false));
    }

    /** The parts of a listed Clinic this test compares. */
    private record ListedClinic(String id, boolean active) {}
}
