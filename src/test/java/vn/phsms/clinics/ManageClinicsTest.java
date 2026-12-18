package vn.phsms.clinics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.LIST;
import static vn.phsms.clinics.ClinicsApi.CLINIC;
import static vn.phsms.clinics.ClinicsApi.CLINICS;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.requestEditClinic;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import vn.phsms.clinics.ClinicsApi.CreatedClinic;
import vn.phsms.support.ApiTest;

class ManageClinicsTest extends ApiTest {

    @Test
    void admin_creates_a_clinic_and_reads_it_back() {
        // given
        var admin = asFirstAdmin();
        var name = uniqueClinicName();

        // when
        var created = admin.post()
                .uri(CLINICS)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "name", name,
                        "address", "12 Nguyen Hue, District 1, Ho Chi Minh City",
                        "phone", "028 3822 1234"))
                .exchange();

        // then
        var location = created.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.id")
                .isNotEmpty()
                .jsonPath("$.name")
                .isEqualTo(name)
                .jsonPath("$.active")
                .isEqualTo(true)
                .returnResult()
                .getResponseHeaders()
                .getLocation();
        assertThat(location).isNotNull();
        admin.get()
                .uri(location)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo(name)
                .jsonPath("$.address")
                .isEqualTo("12 Nguyen Hue, District 1, Ho Chi Minh City")
                .jsonPath("$.phone")
                .isEqualTo("028 3822 1234")
                .jsonPath("$.active")
                .isEqualTo(true);
    }

    @Test
    void admin_edits_the_name_address_and_phone_of_a_clinic() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        var newName = uniqueClinicName();

        // when
        var response = admin.put()
                .uri(CLINIC, clinic.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "name",
                        newName,
                        "address",
                        "45 Le Loi, Hai Chau, Da Nang",
                        "phone",
                        "0236 3812 345",
                        "version",
                        clinic.version()))
                .exchange();

        // then
        response.expectStatus().isOk();
        admin.get()
                .uri(CLINIC, clinic.id())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo(newName)
                .jsonPath("$.address")
                .isEqualTo("45 Le Loi, Hai Chau, Da Nang")
                .jsonPath("$.phone")
                .isEqualTo("0236 3812 345");
    }

    @Test
    void admin_lists_clinics_including_the_ones_they_created() {
        // given
        var admin = asFirstAdmin();
        var first = createClinic(admin, uniqueClinicName());
        var second = createClinic(admin, uniqueClinicName());

        // when
        var response = admin.get().uri(CLINICS).exchange();

        // then
        var listed = response.expectStatus()
                .isOk()
                .returnResult(new ParameterizedTypeReference<List<CreatedClinic>>() {})
                .getResponseBody();
        assertThat(listed).extracting(CreatedClinic::id).contains(first.id(), second.id());
    }

    @Test
    void clinic_without_a_name_or_with_an_invalid_phone_is_refused() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = admin.post()
                .uri(CLINICS)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", " ", "address", "1 Tran Hung Dao, Hoan Kiem, Ha Noi", "phone", "call us"))
                .exchange();

        // then
        response.expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("validation-failed")
                .jsonPath("$.errors[*].field")
                .value(fields -> assertThat(fields).asInstanceOf(LIST).containsExactlyInAnyOrder("name", "phone"));
    }

    @Test
    void reading_an_unknown_clinic_answers_clinic_not_found() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = admin.get().uri(CLINIC, UUID.randomUUID()).exchange();

        // then
        response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("clinic-not-found");
    }

    @Test
    void edit_based_on_an_outdated_version_of_a_clinic_is_refused_as_concurrent_modification() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        requestEditClinic(admin, clinic.id(), uniqueClinicName(), clinic.version())
                .expectStatus()
                .isOk();

        // when
        var response = requestEditClinic(admin, clinic.id(), uniqueClinicName(), clinic.version());

        // then
        response.expectStatus().isEqualTo(409).expectBody().jsonPath("$.code").isEqualTo("concurrent-modification");
    }
}
