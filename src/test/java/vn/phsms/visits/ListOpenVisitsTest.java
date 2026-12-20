package vn.phsms.visits;

import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.visits.VisitsApi.requestOpenVisits;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

class ListOpenVisitsTest extends ApiTest {

    private UUID clinicId;
    private RestTestClient staffMember;
    private UUID veterinarianId;
    private UUID petId;

    @BeforeEach
    void customerBringsTheirPet() {
        clinicId = createUniqueClinic();
        staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        veterinarianId = createStaffMember("VETERINARIAN", clinicId).id();
        petId = addPetOfCustomer(
                staffMember, createCustomer(staffMember, "Nguyễn Thị Hoa", uniquePhoneNumber()), dog("Vàng"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN"})
    void staff_list_the_open_visits_of_their_clinic_only_earliest_started_first(String role) {
        // given
        var first = startVisit(staffMember, clinicId, petId, veterinarianId);
        clock.advance(Duration.ofMinutes(1));
        var second = startVisit(staffMember, clinicId, petId, veterinarianId);
        var otherClinicId = createUniqueClinic();
        startVisit(
                asNewStaffMember("CUSTOMER_SERVICE_STAFF", otherClinicId),
                otherClinicId,
                petId,
                createStaffMember("VETERINARIAN", otherClinicId).id());

        // when
        var response = requestOpenVisits(asNewStaffMember(role, clinicId), clinicId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(2)
                .jsonPath("$[0].id")
                .isEqualTo(first.toString())
                .jsonPath("$[0].petName")
                .isEqualTo("Vàng")
                .jsonPath("$[1].id")
                .isEqualTo(second.toString());
    }

    @Test
    void clinic_without_open_visits_has_an_empty_list() {
        // given
        var withoutVisits = clinicId;

        // when
        var response = requestOpenVisits(staffMember, withoutVisits);

        // then
        response.expectStatus().isOk().expectBody().json("[]", JsonCompareMode.STRICT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN"})
    void staff_cannot_list_the_open_visits_of_another_clinic(String role) {
        // given
        var staffOfAnotherClinic = asNewStaffMember(role);

        // when
        var response = requestOpenVisits(staffOfAnotherClinic, clinicId);

        // then
        expectRefused(response, 403, "not-your-clinic");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "CUSTOMER"})
    void only_staff_of_a_clinic_list_its_open_visits(String role) {
        // given
        var notStaffOfAClinic = signedInAs(role);

        // when
        var response = requestOpenVisits(notStaffOfAClinic, clinicId);

        // then
        expectForbidden(response);
    }
}
