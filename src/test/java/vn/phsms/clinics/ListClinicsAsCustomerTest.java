package vn.phsms.clinics;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.clinics.ClinicsApi.CLINICS;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.requestDeactivateClinic;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import vn.phsms.support.ApiTest;

class ListClinicsAsCustomerTest extends ApiTest {

    @Test
    void customer_lists_active_clinics_by_name_without_the_deactivated_ones() {
        // given
        var admin = asFirstAdmin();
        var suffix = " " + UUID.randomUUID();
        var last = createClinic(admin, "Clinic C" + suffix);
        var first = createClinic(admin, "Clinic A" + suffix);
        var deactivated = createClinic(admin, "Clinic B" + suffix);
        requestDeactivateClinic(admin, deactivated.id()).expectStatus().isOk();

        // when
        var response = signedInAs("CUSTOMER").get().uri(CLINICS).exchange();

        // then
        var listed = response.expectStatus()
                .isOk()
                .returnResult(new ParameterizedTypeReference<List<ListedClinic>>() {})
                .getResponseBody();
        assertThat(listed)
                .filteredOn(clinic -> clinic.name().endsWith(suffix))
                .containsExactly(
                        new ListedClinic(
                                first.id(), "Clinic A" + suffix, "1 Tran Hung Dao, Hoan Kiem, Ha Noi", "024 3825 0000"),
                        new ListedClinic(
                                last.id(), "Clinic C" + suffix, "1 Tran Hung Dao, Hoan Kiem, Ha Noi", "024 3825 0000"));
    }

    /** What a Customer needs to pick a Clinic. */
    private record ListedClinic(UUID id, String name, String address, String phone) {}
}
