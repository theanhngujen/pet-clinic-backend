package vn.phsms.visits;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/** Requests to the Visit endpoints that several tests share, also those of other modules. */
public final class VisitsApi {

    static final String CLINIC_VISITS = "/api/v1/clinics/{id}/visits";
    static final String VISIT = "/api/v1/visits/{id}";

    private VisitsApi() {}

    /** Starts a walk-in Visit, or an Emergency Visit, without an Appointment at this Clinic. */
    static ResponseSpec requestStartVisit(
            RestTestClient staffMember, UUID clinicId, UUID petId, UUID veterinarianId, boolean emergency) {
        return requestStartVisit(
                staffMember,
                clinicId,
                Map.of("petId", petId, "veterinarianId", veterinarianId, "emergency", emergency));
    }

    static ResponseSpec requestStartVisit(RestTestClient staffMember, UUID clinicId, Map<String, Object> visit) {
        return staffMember
                .post()
                .uri(CLINIC_VISITS, clinicId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(visit)
                .exchange();
    }

    /** Starts a walk-in Visit and returns its id, failing the test if it is refused. */
    public static UUID startVisit(RestTestClient staffMember, UUID clinicId, UUID petId, UUID veterinarianId) {
        return requestStartVisit(staffMember, clinicId, petId, veterinarianId, false)
                .expectStatus()
                .isCreated()
                .returnResult(Identified.class)
                .getResponseBody()
                .id();
    }

    public static ResponseSpec requestOpenVisits(RestTestClient staffMember, UUID clinicId) {
        return staffMember.get().uri(CLINIC_VISITS + "/open", clinicId).exchange();
    }

    static ResponseSpec requestRecordWeight(RestTestClient staffMember, UUID visitId, double weightKg, long version) {
        return requestRecordWeight(staffMember, visitId, Map.of("weightKg", weightKg, "version", version));
    }

    static ResponseSpec requestRecordWeight(RestTestClient staffMember, UUID visitId, Map<String, Object> weight) {
        return staffMember
                .put()
                .uri(VISIT + "/weight", visitId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(weight)
                .exchange();
    }

    /** Records the weight at a Visit nobody changed yet and returns its new version, failing the test if refused. */
    public static long recordWeight(RestTestClient staffMember, UUID visitId, double weightKg) {
        return requestRecordWeight(staffMember, visitId, weightKg, 0)
                .expectStatus()
                .isOk()
                .returnResult(Versioned.class)
                .getResponseBody()
                .version();
    }

    static ResponseSpec requestCompleteVisit(RestTestClient staffMember, UUID visitId) {
        return staffMember.post().uri(VISIT + "/complete", visitId).exchange();
    }

    /** Completes a Visit whose weight is recorded, failing the test if it is refused. */
    public static void completeVisit(RestTestClient staffMember, UUID visitId) {
        requestCompleteVisit(staffMember, visitId).expectStatus().isOk();
    }

    /** A Medical Record with every part written, Internal Note included. */
    static Map<String, Object> medicalRecord(String diagnosis, long version) {
        return Map.of(
                "symptoms",
                "Itching behind the ears",
                "diagnosis",
                diagnosis,
                "treatmentPlan",
                "Ear drops twice a day for a week",
                "internalNote",
                "Customer seemed unsure about the diet",
                "version",
                version);
    }

    static ResponseSpec requestWriteMedicalRecord(
            RestTestClient veterinarian, UUID visitId, Map<String, Object> medicalRecord) {
        return veterinarian
                .put()
                .uri(VISIT + "/medical-record", visitId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(medicalRecord)
                .exchange();
    }

    /** Writes the Medical Record of a Visit at this version and returns the new one, failing the test if refused. */
    public static long writeMedicalRecord(RestTestClient veterinarian, UUID visitId, String diagnosis, long version) {
        return requestWriteMedicalRecord(veterinarian, visitId, medicalRecord(diagnosis, version))
                .expectStatus()
                .isOk()
                .returnResult(Versioned.class)
                .getResponseBody()
                .version();
    }

    static ResponseSpec requestAddAddendum(RestTestClient veterinarian, UUID visitId, Map<String, Object> addendum) {
        return veterinarian
                .post()
                .uri(VISIT + "/addenda", visitId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(addendum)
                .exchange();
    }

    /** Adds an Addendum to the locked Medical Record of a Visit, failing the test if it is refused. */
    public static void addAddendum(RestTestClient veterinarian, UUID visitId, String text) {
        requestAddAddendum(veterinarian, visitId, Map.of("text", text))
                .expectStatus()
                .isCreated();
    }

    static ResponseSpec requestVisitsOfPet(RestTestClient staffMember, UUID petId) {
        return staffMember.get().uri("/api/v1/pets/{id}/visits", petId).exchange();
    }

    static ResponseSpec requestVisitsOfOwnPet(RestTestClient customer, UUID petId) {
        return customer.get()
                .uri("/api/v1/customers/me/pets/{id}/visits", petId)
                .exchange();
    }

    /** The id of a Visit. */
    private record Identified(UUID id) {}

    /** The version of a Visit. */
    private record Versioned(long version) {}
}
