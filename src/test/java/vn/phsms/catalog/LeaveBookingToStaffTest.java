package vn.phsms.catalog;

import static vn.phsms.catalog.CatalogApi.SERVICE_CATEGORIES;
import static vn.phsms.catalog.CatalogApi.SERVICE_CATEGORY;
import static vn.phsms.catalog.CatalogApi.createServiceCategory;
import static vn.phsms.catalog.CatalogApi.createServiceCategoryBookedByStaffOnly;
import static vn.phsms.catalog.CatalogApi.requestCreateServiceCategory;
import static vn.phsms.catalog.CatalogApi.requestEdit;
import static vn.phsms.catalog.CatalogApi.requestLeaveBookingToStaff;
import static vn.phsms.catalog.CatalogApi.requestRenameServiceCategory;
import static vn.phsms.catalog.CatalogApi.serviceCategory;
import static vn.phsms.catalog.CatalogApi.uniqueServiceCategoryName;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

class LeaveBookingToStaffTest extends ApiTest {

    @Test
    void customers_book_a_new_service_category_unless_the_admin_says_otherwise() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = requestCreateServiceCategory(admin, uniqueServiceCategoryName());

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.bookedByStaffOnly")
                .isEqualTo(false);
    }

    @Test
    void admin_creates_a_service_category_that_only_staff_book() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = requestCreateServiceCategory(admin, serviceCategory(uniqueServiceCategoryName(), true));

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.bookedByStaffOnly")
                .isEqualTo(true);
    }

    @Test
    void admin_leaves_the_booking_of_a_service_category_to_staff() {
        // given
        var admin = asFirstAdmin();
        var name = uniqueServiceCategoryName();
        var category = createServiceCategory(admin, name);

        // when
        var response = requestLeaveBookingToStaff(admin, category.id(), name, category.version());

        // then
        response.expectStatus().isOk();
        expectBookedByStaffOnly(admin, category.id(), true);
    }

    @Test
    void admin_opens_the_booking_to_customers_again() {
        // given
        var admin = asFirstAdmin();
        var category = createServiceCategoryBookedByStaffOnly(admin);

        // when
        var response =
                requestRenameServiceCategory(admin, category.id(), uniqueServiceCategoryName(), category.version());

        // then
        response.expectStatus().isOk();
        expectBookedByStaffOnly(admin, category.id(), false);
    }

    @Test
    void edit_that_does_not_say_who_books_is_refused_and_changes_nothing() {
        // given
        var admin = asFirstAdmin();
        var category = createServiceCategoryBookedByStaffOnly(admin);
        Map<String, Object> nameOnly = Map.of("name", uniqueServiceCategoryName());

        // when
        var response = requestEdit(admin, SERVICE_CATEGORY, category.id(), nameOnly, category.version());

        // then
        expectRefused(response, 400, "validation-failed");
        expectBookedByStaffOnly(admin, category.id(), true);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "VETERINARIAN", "CUSTOMER_SERVICE_STAFF", "CUSTOMER"})
    void every_signed_in_person_sees_that_only_staff_book_a_service_category(String role) {
        // given
        var categoryId = createServiceCategoryBookedByStaffOnly(asFirstAdmin()).id();
        var reader = signedInAs(role);

        // when
        var response = reader.get().uri(SERVICE_CATEGORIES).exchange();

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[?(@.id == '" + categoryId + "')].bookedByStaffOnly")
                .isEqualTo(List.of(true));
        expectBookedByStaffOnly(reader, categoryId, true);
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF", "CUSTOMER"})
    void only_admins_say_who_books_a_service_category(String role) {
        // given
        var admin = asFirstAdmin();
        var name = uniqueServiceCategoryName();
        var category = createServiceCategory(admin, name);
        var nonAdmin = signedInAs(role);

        // when
        var response = requestLeaveBookingToStaff(nonAdmin, category.id(), name, category.version());

        // then
        expectForbidden(response);
        expectBookedByStaffOnly(admin, category.id(), false);
    }

    private static void expectBookedByStaffOnly(RestTestClient reader, UUID categoryId, boolean expected) {
        reader.get()
                .uri(SERVICE_CATEGORY, categoryId)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.bookedByStaffOnly")
                .isEqualTo(expected);
    }
}
