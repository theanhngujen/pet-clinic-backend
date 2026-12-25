package vn.phsms.customers;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.catalog.CatalogApi.chooseServiceOfMicrochipImplants;
import static vn.phsms.customers.MicrochipsApi.correctMicrochipNumber;
import static vn.phsms.customers.MicrochipsApi.recordMicrochip;
import static vn.phsms.customers.MicrochipsApi.requestPetsWithMicrochip;
import static vn.phsms.customers.MicrochipsApi.requestRecordMicrochip;
import static vn.phsms.customers.MicrochipsApi.uniqueMicrochipNumber;
import static vn.phsms.visits.VisitsApi.implantMicrochip;
import static vn.phsms.visits.VisitsApi.requestImplantMicrochip;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import vn.phsms.support.ApiTest;

@ExtendWith(OutputCaptureExtension.class)
class KeepMicrochipNumbersOutOfLogsTest extends ApiTest {

    @Test
    void numbers_recorded_corrected_searched_for_or_refused_are_never_logged(CapturedOutput output) {
        // given
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var petId = addPetOfNewCustomer(customerServiceStaff);
        var number = uniqueMicrochipNumber();
        recordMicrochip(customerServiceStaff, petId, number);
        var correct = uniqueMicrochipNumber();
        var otherPetId = addPetOfNewCustomer(customerServiceStaff);

        // when
        var duplicate = requestRecordMicrochip(customerServiceStaff, otherPetId, Map.of("number", number));
        var invalid = requestRecordMicrochip(customerServiceStaff, otherPetId, Map.of("number", number + "0"));
        var malformed =
                requestRecordMicrochip(customerServiceStaff, otherPetId, Map.of("number", Long.parseLong(number)));
        var invalidSearch = requestPetsWithMicrochip(customerServiceStaff, number + "0");
        correctMicrochipNumber(customerServiceStaff, petId, correct);
        recordMicrochip(customerServiceStaff, otherPetId, number);
        requestPetsWithMicrochip(customerServiceStaff, number).expectStatus().isOk();

        // then
        expectRefused(duplicate, 409, "duplicate-microchip");
        expectRefused(invalid, 400, "invalid-microchip-number");
        expectRefused(malformed, 400, "malformed-request");
        expectRefused(invalidSearch, 400, "invalid-microchip-number");
        assertThat(output.getAll())
                .contains("recorded the Microchip of Pet " + otherPetId)
                .contains("corrected the Microchip number of Pet " + petId)
                .doesNotContain(number)
                .doesNotContain(correct);
    }

    @Test
    void numbers_implanted_or_refused_at_a_visit_are_never_logged(CapturedOutput output) {
        // given
        chooseServiceOfMicrochipImplants(asFirstAdmin(), createUniqueService(350_000));
        var assigned = createStaffMember("VETERINARIAN");
        var veterinarian = signedIn(signIn(assigned.username(), assigned.password()));
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", assigned.clinicId());
        var petId = addPetOfNewCustomer(customerServiceStaff);
        var visitId = startVisit(customerServiceStaff, assigned.clinicId(), petId, assigned.id());
        var number = uniqueMicrochipNumber();
        var numberOfAnotherPet = uniqueMicrochipNumber();
        recordMicrochip(customerServiceStaff, addPetOfNewCustomer(customerServiceStaff), numberOfAnotherPet);

        // when
        var duplicate = requestImplantMicrochip(veterinarian, visitId, Map.of("number", numberOfAnotherPet));
        var invalid = requestImplantMicrochip(veterinarian, visitId, Map.of("number", number + "0"));
        implantMicrochip(veterinarian, visitId, number);
        var again = requestImplantMicrochip(veterinarian, visitId, Map.of("number", number));

        // then
        expectRefused(duplicate, 409, "duplicate-microchip");
        expectRefused(invalid, 400, "invalid-microchip-number");
        expectRefused(again, 409, "pet-already-has-microchip");
        assertThat(output.getAll())
                .contains("implanted a Microchip at Visit " + visitId)
                .doesNotContain(number)
                .doesNotContain(numberOfAnotherPet);
    }
}
