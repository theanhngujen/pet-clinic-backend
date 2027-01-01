package com.phs.staff;

import static com.phs.staff.StaffApi.STAFF;
import static com.phs.staff.StaffApi.STAFF_MEMBER;
import static com.phs.staff.StaffApi.requestCreateStaffMember;
import static com.phs.staff.StaffApi.requestDeactivateStaffMember;
import static com.phs.staff.StaffApi.requestMoveStaffMember;
import static com.phs.staff.StaffApi.requestResetStaffPassword;

import com.phs.support.ApiTest;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RestrictStaffManagementToAdminsTest extends ApiTest {

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void non_admin_staff_member_is_forbidden_to_create_a_staff_member(String role) {
        // given
        var staffMember = asNewStaffMember(role);
        var clinicId = createUniqueClinic();

        // when
        var response = requestCreateStaffMember(staffMember, "staff-" + UUID.randomUUID(), "VETERINARIAN", clinicId);

        // then
        expectForbidden(response);
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void non_admin_staff_member_is_forbidden_to_list_or_read_staff(String role) {
        // given
        var staffMember = asNewStaffMember(role);
        var colleague = createStaffMember("VETERINARIAN");

        // when
        var list = staffMember.get().uri(STAFF).exchange();
        var read = staffMember.get().uri(STAFF_MEMBER, colleague.id()).exchange();

        // then
        expectForbidden(list);
        expectForbidden(read);
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void non_admin_staff_member_is_forbidden_to_move_a_staff_member_who_stays_in_their_clinic(String role) {
        // given
        var staffMember = asNewStaffMember(role);
        var colleague = createStaffMember("VETERINARIAN");

        // when
        var response = requestMoveStaffMember(staffMember, colleague.id(), createUniqueClinic(), colleague.version());

        // then
        expectForbidden(response);
        asFirstAdmin()
                .get()
                .uri(STAFF_MEMBER, colleague.id())
                .exchange()
                .expectBody()
                .jsonPath("$.clinicId")
                .isEqualTo(colleague.clinicId().toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void non_admin_staff_member_is_forbidden_to_deactivate_a_staff_member_who_can_still_sign_in(String role) {
        // given
        var staffMember = asNewStaffMember(role);
        var colleague = createStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var response = requestDeactivateStaffMember(staffMember, colleague.id());

        // then
        expectForbidden(response);
        requestSignIn(api, colleague.username(), colleague.password())
                .expectStatus()
                .isOk();
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void non_admin_staff_member_is_forbidden_to_reset_a_password_which_keeps_working(String role) {
        // given
        var staffMember = asNewStaffMember(role);
        var colleague = createStaffMember("VETERINARIAN");

        // when
        var response = requestResetStaffPassword(staffMember, colleague.id(), "a-password-they-chose");

        // then
        expectForbidden(response);
        requestSignIn(api, colleague.username(), colleague.password())
                .expectStatus()
                .isOk();
    }
}
