package vn.phsms.visits;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.MicrochipsApi.recordMicrochip;
import static vn.phsms.customers.MicrochipsApi.uniqueMicrochipNumber;
import static vn.phsms.visits.VisitsApi.requestIssueHealthCertificate;
import static vn.phsms.visits.VisitsApi.requestOwnPetHealthCertificates;
import static vn.phsms.visits.VisitsApi.requestPetHealthCertificates;
import static vn.phsms.visits.VisitsApi.requestRevokeHealthCertificate;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import vn.phsms.visits.VisitsApi.HealthCertificate;

@ExtendWith(OutputCaptureExtension.class)
class KeepHealthCertificatesOutOfLogsTest extends WithVisitForHealthCertificate {

    @Test
    void findings_microchip_number_phone_number_and_reason_are_never_logged(CapturedOutput output) {
        // given
        var microchipNumber = uniqueMicrochipNumber();
        recordMicrochip(customerServiceStaff, petId, microchipNumber);
        var customer = signedIn(signInCustomer(customerPhoneNumber));
        var findings = "Tartar on the upper molars";
        var reason = "The Pet has mange";

        // when
        var expired = requestIssueHealthCertificate(
                veterinarian, visitId, Map.of("findings", findings, "expiryDate", "2026-06-01"));
        var malformed = requestIssueHealthCertificate(
                veterinarian, visitId, Map.of("findings", findings, "expiryDate", findings));
        var tooLong = requestIssueHealthCertificate(
                veterinarian, visitId, Map.of("findings", findings.repeat(200), "expiryDate", "2026-06-11"));
        var issued = issueWithFindings(findings);
        var tooLongReason = requestRevokeHealthCertificate(veterinarian, visitId, issued.id(), reason.repeat(50));
        var revoked = requestRevokeHealthCertificate(veterinarian, visitId, issued.id(), reason);
        var revokedAgain = requestRevokeHealthCertificate(veterinarian, visitId, issued.id(), reason);
        var readByStaff = requestPetHealthCertificates(customerServiceStaff, petId);
        var readByCustomer = requestOwnPetHealthCertificates(customer, petId);

        // then
        expectRefused(expired, 400, "expiry-date-not-after-date-of-issue");
        expectRefused(malformed, 400, "malformed-request");
        expectInvalid(tooLong, "findings");
        expectInvalid(tooLongReason, "reason");
        revoked.expectStatus().isOk();
        expectRefused(revokedAgain, 409, "health-certificate-already-revoked");
        expectRecords(readByStaff, issued.id());
        expectRecords(readByCustomer, issued.id());
        assertThat(output.getAll())
                .contains("issued Health Certificate")
                .contains("at Visit " + visitId)
                .contains("revoked Health Certificate " + issued.id())
                .doesNotContain(findings)
                .doesNotContain(reason)
                .doesNotContain(microchipNumber)
                .doesNotContain(customerPhoneNumber.substring(1));
    }

    private HealthCertificate issueWithFindings(String findings) {
        return requestIssueHealthCertificate(
                        veterinarian, visitId, Map.of("findings", findings, "expiryDate", "2026-06-11"))
                .expectStatus()
                .isCreated()
                .returnResult(HealthCertificate.class)
                .getResponseBody();
    }
}
