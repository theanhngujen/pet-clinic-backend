package vn.phsms.staff;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.staff.StaffApi.STAFF;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import vn.phsms.support.ApiTest;

class ListStaffTest extends ApiTest {

    @Test
    void admin_lists_staff_including_the_ones_they_created_with_role_and_clinic() {
        // given
        var admin = asFirstAdmin();
        var veterinarian = createStaffMember("VETERINARIAN");
        var customerServiceStaff = createStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var response = admin.get().uri(STAFF).exchange();

        // then
        var listed = response.expectStatus()
                .isOk()
                .returnResult(new ParameterizedTypeReference<List<ListedStaffMember>>() {})
                .getResponseBody();
        assertThat(listed)
                .contains(
                        new ListedStaffMember(veterinarian.id(), "VETERINARIAN", veterinarian.clinicId()),
                        new ListedStaffMember(
                                customerServiceStaff.id(), "CUSTOMER_SERVICE_STAFF", customerServiceStaff.clinicId()));
    }

    /** The parts of a listed staff member this test compares. */
    private record ListedStaffMember(UUID id, String role, UUID clinicId) {}
}
