package vn.phsms.clinics;

import static vn.phsms.clinics.ClinicsApi.SLOT_CAPACITIES;
import static vn.phsms.clinics.ClinicsApi.capacityOf;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.expectSlotCapacity;
import static vn.phsms.clinics.ClinicsApi.requestSetSlotCapacities;
import static vn.phsms.clinics.ClinicsApi.setSlotCapacities;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.phsms.support.ApiTest;

class SetSlotCapacityTest extends ApiTest {

    @Test
    void admin_sets_the_slot_capacity_of_each_service_category_and_reads_them_back() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        var vaccination = createUniqueServiceCategory();
        var grooming = createUniqueServiceCategory();

        // when
        var response = requestSetSlotCapacities(
                admin, clinic.id(), clinic.version(), List.of(capacityOf(vaccination, 3), capacityOf(grooming, 0)));

        // then
        response.expectStatus().isOk();
        admin.get()
                .uri(SLOT_CAPACITIES, clinic.id())
                .exchange()
                .expectBody()
                .jsonPath("$.slotCapacities.length()")
                .isEqualTo(2);
        expectSlotCapacity(admin, clinic.id(), vaccination, 3);
        expectSlotCapacity(admin, clinic.id(), grooming, 0);
    }

    @Test
    void admin_changes_a_slot_capacity_and_one_left_out_is_no_longer_set() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        var vaccination = createUniqueServiceCategory();
        var grooming = createUniqueServiceCategory();
        var version = setSlotCapacities(
                admin, clinic.id(), clinic.version(), List.of(capacityOf(vaccination, 3), capacityOf(grooming, 2)));

        // when
        var response = requestSetSlotCapacities(admin, clinic.id(), version, List.of(capacityOf(vaccination, 5)));

        // then
        response.expectStatus().isOk();
        admin.get()
                .uri(SLOT_CAPACITIES, clinic.id())
                .exchange()
                .expectBody()
                .jsonPath("$.slotCapacities.length()")
                .isEqualTo(1);
        expectSlotCapacity(admin, clinic.id(), vaccination, 5);
    }

    @Test
    void same_service_category_may_have_another_slot_capacity_at_another_clinic() {
        // given
        var admin = asFirstAdmin();
        var first = createClinic(admin, uniqueClinicName());
        var second = createClinic(admin, uniqueClinicName());
        var grooming = createUniqueServiceCategory();

        // when
        setSlotCapacities(admin, first.id(), first.version(), List.of(capacityOf(grooming, 1)));
        setSlotCapacities(admin, second.id(), second.version(), List.of(capacityOf(grooming, 4)));

        // then
        expectSlotCapacity(admin, first.id(), grooming, 1);
        expectSlotCapacity(admin, second.id(), grooming, 4);
    }

    @Test
    void new_clinic_has_no_slot_capacity_until_it_is_set() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());

        // when
        var response = admin.get().uri(SLOT_CAPACITIES, clinic.id()).exchange();

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.slotCapacities").isEmpty();
    }

    @Test
    void negative_slot_capacity_is_rejected_and_the_stored_one_is_left_unchanged() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        var grooming = createUniqueServiceCategory();
        var version = setSlotCapacities(admin, clinic.id(), clinic.version(), List.of(capacityOf(grooming, 2)));

        // when
        var response = requestSetSlotCapacities(admin, clinic.id(), version, List.of(capacityOf(grooming, -1)));

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("negative-slot-capacity");
        expectSlotCapacity(admin, clinic.id(), grooming, 2);
    }

    @Test
    void slot_capacity_above_a_thousand_appointments_is_rejected() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        var grooming = createUniqueServiceCategory();

        // when
        var response =
                requestSetSlotCapacities(admin, clinic.id(), clinic.version(), List.of(capacityOf(grooming, 1_001)));

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("validation-failed");
    }

    @Test
    void naming_the_same_service_category_twice_is_rejected() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        var grooming = createUniqueServiceCategory();

        // when
        var response = requestSetSlotCapacities(
                admin, clinic.id(), clinic.version(), List.of(capacityOf(grooming, 1), capacityOf(grooming, 2)));

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("duplicate-service-category");
    }

    @Test
    void slot_capacity_of_an_unknown_service_category_answers_service_category_not_found() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        var unknown = UUID.randomUUID();

        // when
        var response = requestSetSlotCapacities(admin, clinic.id(), clinic.version(), List.of(capacityOf(unknown, 2)));

        // then
        response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("service-category-not-found");
    }

    @Test
    void slot_capacity_of_an_unknown_clinic_answers_clinic_not_found() {
        // given
        var admin = asFirstAdmin();
        var grooming = createUniqueServiceCategory();

        // when
        var response = requestSetSlotCapacities(admin, UUID.randomUUID(), 0, List.of(capacityOf(grooming, 2)));

        // then
        response.expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("clinic-not-found");
    }

    @Test
    void slot_capacity_based_on_an_outdated_version_of_the_clinic_is_refused_as_concurrent_modification() {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        var grooming = createUniqueServiceCategory();
        setSlotCapacities(admin, clinic.id(), clinic.version(), List.of(capacityOf(grooming, 2)));

        // when
        var response = requestSetSlotCapacities(admin, clinic.id(), clinic.version(), List.of(capacityOf(grooming, 3)));

        // then
        response.expectStatus().isEqualTo(409).expectBody().jsonPath("$.code").isEqualTo("concurrent-modification");
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.5, 2.9})
    void slot_capacity_that_is_not_a_whole_number_is_rejected(double capacity) {
        // given
        var admin = asFirstAdmin();
        var clinic = createClinic(admin, uniqueClinicName());
        var grooming = createUniqueServiceCategory();

        // when
        var response = requestSetSlotCapacities(
                admin,
                clinic.id(),
                clinic.version(),
                List.of(Map.of("serviceCategoryId", grooming, "capacity", capacity)));

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("malformed-request");
    }
}
