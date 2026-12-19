package vn.phsms.clinics;

import static vn.phsms.clinics.ClinicsApi.SLOT_CAPACITIES;
import static vn.phsms.clinics.ClinicsApi.capacityOf;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.expectSlotCapacity;
import static vn.phsms.clinics.ClinicsApi.requestSetSlotCapacities;
import static vn.phsms.clinics.ClinicsApi.setSlotCapacities;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.phsms.support.ApiTest;

class RestrictSlotCapacityToAdminsTest extends ApiTest {

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void non_admin_staff_member_reads_slot_capacity_but_is_forbidden_to_set_it(String role) {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        var grooming = createUniqueServiceCategory();
        var version = setSlotCapacities(admin, clinic.id(), clinic.version(), List.of(capacityOf(grooming, 2)));
        var staffMember = asNewStaffMember(role);

        // when
        var response = requestSetSlotCapacities(staffMember, clinic.id(), version, List.of(capacityOf(grooming, 9)));

        // then
        expectForbidden(response);
        expectSlotCapacity(staffMember, clinic.id(), grooming, 2);
    }

    @Test
    void customer_is_forbidden_to_read_or_set_slot_capacity() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        var grooming = createUniqueServiceCategory();
        var customer = signedIn(signInCustomer(uniquePhoneNumber()));

        // when
        var read = customer.get().uri(SLOT_CAPACITIES, clinic.id()).exchange();
        var set = requestSetSlotCapacities(customer, clinic.id(), clinic.version(), List.of(capacityOf(grooming, 9)));

        // then
        expectForbidden(read);
        expectForbidden(set);
    }
}
