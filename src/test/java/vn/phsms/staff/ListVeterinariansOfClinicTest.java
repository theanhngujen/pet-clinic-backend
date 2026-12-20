package vn.phsms.staff;

import static vn.phsms.staff.StaffApi.requestDeactivateStaffMember;
import static vn.phsms.staff.StaffApi.requestVeterinarians;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;
import vn.phsms.support.ApiTest;

class ListVeterinariansOfClinicTest extends ApiTest {

    @Test
    void customer_service_staff_list_the_active_veterinarians_of_their_clinic() {
        // given
        var clinicId = createUniqueClinic();
        var veterinarian = createStaffMember("VETERINARIAN", clinicId);
        var deactivated = createStaffMember("VETERINARIAN", clinicId);
        requestDeactivateStaffMember(asFirstAdmin(), deactivated.id())
                .expectStatus()
                .isOk();
        createStaffMember("VETERINARIAN");

        // when
        var response = requestVeterinarians(asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId), clinicId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .json("""
                        [{"id": "%s", "username": "%s"}]
                        """.formatted(veterinarian.id(), veterinarian.username()), JsonCompareMode.STRICT);
    }

    @Test
    void customer_service_staff_cannot_list_the_veterinarians_of_another_clinic() {
        // given
        var staffOfAnotherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var response = requestVeterinarians(staffOfAnotherClinic, createUniqueClinic());

        // then
        expectRefused(response, 403, "not-your-clinic");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "VETERINARIAN", "CUSTOMER"})
    void only_customer_service_staff_list_the_veterinarians_of_a_clinic(String role) {
        // given
        var notCustomerServiceStaff = signedInAs(role);

        // when
        var response = requestVeterinarians(notCustomerServiceStaff, createUniqueClinic());

        // then
        expectForbidden(response);
    }
}
