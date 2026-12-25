package vn.phsms.visits;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.MicrochipsApi.recordMicrochip;
import static vn.phsms.customers.MicrochipsApi.uniqueMicrochipNumber;
import static vn.phsms.visits.VisitsApi.requestIssueHealthCertificate;
import static vn.phsms.visits.VisitsApi.requestOwnPetHealthCertificates;
import static vn.phsms.visits.VisitsApi.requestPetHealthCertificates;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class KeepHealthCertificatesOutOfLogsTest extends WithVisitForHealthCertificate {

    @Test
    void findings_microchip_number_and_phone_number_are_never_logged(CapturedOutput output) {
        // given
        var microchipNumber = uniqueMicrochipNumber();
        recordMicrochip(customerServiceStaff, petId, microchipNumber);
        var customer = signedIn(signInCustomer(customerPhoneNumber));
        var findings = "Tartar on the upper molars";

        // when
        var expired = requestIssueHealthCertificate(
                veterinarian, visitId, Map.of("findings", findings, "expiryDate", "2026-06-01"));
        var malformed = requestIssueHealthCertificate(
                veterinarian, visitId, Map.of("findings", findings, "expiryDate", findings));
        var tooLong = requestIssueHealthCertificate(
                veterinarian, visitId, Map.of("findings", findings.repeat(200), "expiryDate", "2026-06-11"));
        var issued = requestIssueHealthCertificate(
                veterinarian, visitId, Map.of("findings", findings, "expiryDate", "2026-06-11"));
        var readByStaff = requestPetHealthCertificates(customerServiceStaff, petId);
        var readByCustomer = requestOwnPetHealthCertificates(customer, petId);

        // then
        expectRefused(expired, 400, "expiry-date-not-after-date-of-issue");
        expectRefused(malformed, 400, "malformed-request");
        expectInvalid(tooLong, "findings");
        issued.expectStatus().isCreated();
        expectSameRecords(readByStaff, readByCustomer);
        assertThat(output.getAll())
                .contains("issued Health Certificate")
                .contains("at Visit " + visitId)
                .doesNotContain(findings)
                .doesNotContain(microchipNumber)
                .doesNotContain(customerPhoneNumber.substring(1));
    }
}
