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
    static final String SERVICES_PERFORMED = VISIT + "/services";
    static final String PRESCRIPTION = VISIT + "/prescription/medicines";
    static final String VACCINATIONS = VISIT + "/vaccinations";
    static final String OWN_PET_VISITS = "/api/v1/customers/me/pets/{id}/visits";
    static final String OWN_PET_PRESCRIPTIONS = "/api/v1/customers/me/pets/{id}/prescriptions";
    static final String OWN_PET_VACCINATIONS = "/api/v1/customers/me/pets/{id}/vaccinations";
    static final String PET_VISITS = "/api/v1/pets/{id}/visits";
    static final String PET_VACCINATIONS = "/api/v1/pets/{id}/vaccinations";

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

    /** Reads the Visits of a Clinic that started on this date. */
    public static ResponseSpec requestVisitsOnDate(RestTestClient staffMember, UUID clinicId, String date) {
        return staffMember
                .get()
                .uri(CLINIC_VISITS + "?date={date}", clinicId, date)
                .exchange();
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

    static ResponseSpec requestAddService(RestTestClient staffMember, UUID visitId, UUID serviceId) {
        return requestAddService(staffMember, visitId, Map.of("serviceId", serviceId));
    }

    static ResponseSpec requestAddService(RestTestClient staffMember, UUID visitId, Map<String, Object> service) {
        return staffMember
                .post()
                .uri(SERVICES_PERFORMED, visitId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(service)
                .exchange();
    }

    /** Adds a Service performed to an open Visit and returns its line, failing the test if it is refused. */
    public static ServicePerformed addService(RestTestClient staffMember, UUID visitId, UUID serviceId) {
        return requestAddService(staffMember, visitId, serviceId)
                .expectStatus()
                .isCreated()
                .returnResult(ServicePerformed.class)
                .getResponseBody();
    }

    static ResponseSpec requestServicesPerformed(RestTestClient staffMember, UUID visitId) {
        return staffMember.get().uri(SERVICES_PERFORMED, visitId).exchange();
    }

    static ResponseSpec requestOverridePrice(
            RestTestClient staffMember, UUID visitId, UUID servicePerformedId, Map<String, Object> override) {
        return staffMember
                .put()
                .uri(SERVICES_PERFORMED + "/{servicePerformedId}/price", visitId, servicePerformedId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(override)
                .exchange();
    }

    /** Charges another price for a Service performed at an open Visit, failing the test if it is refused. */
    public static void overridePrice(
            RestTestClient veterinarian, UUID visitId, ServicePerformed performed, long price, String reason) {
        requestOverridePrice(
                        veterinarian,
                        visitId,
                        performed.id(),
                        Map.of("price", price, "reason", reason, "version", performed.version()))
                .expectStatus()
                .isOk();
    }

    static ResponseSpec requestRemoveService(RestTestClient staffMember, UUID visitId, UUID servicePerformedId) {
        return staffMember
                .delete()
                .uri(SERVICES_PERFORMED + "/{servicePerformedId}", visitId, servicePerformedId)
                .exchange();
    }

    /** Removes a Service performed from an open Visit, failing the test if it is refused. */
    public static void removeService(RestTestClient staffMember, UUID visitId, UUID servicePerformedId) {
        requestRemoveService(staffMember, visitId, servicePerformedId)
                .expectStatus()
                .isOk();
    }

    static ResponseSpec requestPrescribe(
            RestTestClient staffMember, UUID visitId, UUID medicineId, String dosage, int quantity) {
        return requestPrescribe(
                staffMember, visitId, Map.of("medicineId", medicineId, "dosage", dosage, "quantity", quantity));
    }

    static ResponseSpec requestPrescribe(RestTestClient staffMember, UUID visitId, Map<String, Object> medicine) {
        return staffMember
                .post()
                .uri(PRESCRIPTION, visitId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(medicine)
                .exchange();
    }

    /** Adds a Medicine to the Prescription of an open Visit, failing the test if it is refused. */
    public static void prescribe(
            RestTestClient veterinarian, UUID visitId, UUID medicineId, String dosage, int quantity) {
        requestPrescribe(veterinarian, visitId, medicineId, dosage, quantity)
                .expectStatus()
                .isCreated();
    }

    static ResponseSpec requestPetVisits(RestTestClient staffMember, UUID petId) {
        return staffMember.get().uri(PET_VISITS, petId).exchange();
    }

    static ResponseSpec requestPrescription(RestTestClient staffMember, UUID visitId) {
        return staffMember.get().uri(PRESCRIPTION, visitId).exchange();
    }

    /** Records a Vaccination whose Next Due Date is the one its Vaccine suggests. */
    static ResponseSpec requestVaccinate(RestTestClient staffMember, UUID visitId, UUID vaccineId) {
        return requestVaccinate(staffMember, visitId, Map.of("vaccineId", vaccineId));
    }

    public static ResponseSpec requestVaccinate(
            RestTestClient staffMember, UUID visitId, Map<String, Object> vaccination) {
        return staffMember
                .post()
                .uri(VACCINATIONS, visitId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(vaccination)
                .exchange();
    }

    /** Records a Vaccination at an open Visit, failing the test if it is refused. */
    public static void vaccinate(RestTestClient veterinarian, UUID visitId, UUID vaccineId) {
        requestVaccinate(veterinarian, visitId, vaccineId).expectStatus().isCreated();
    }

    static ResponseSpec requestOwnPetVaccinations(RestTestClient customer, UUID petId) {
        return customer.get().uri(OWN_PET_VACCINATIONS, petId).exchange();
    }

    public static ResponseSpec requestPetVaccinations(RestTestClient staffMember, UUID petId) {
        return staffMember.get().uri(PET_VACCINATIONS, petId).exchange();
    }

    static ResponseSpec requestOwnPetPrescriptions(RestTestClient customer, UUID petId) {
        return customer.get().uri(OWN_PET_PRESCRIPTIONS, petId).exchange();
    }

    static ResponseSpec requestOwnPetVisits(RestTestClient customer, UUID petId) {
        return customer.get().uri(OWN_PET_VISITS, petId).exchange();
    }

    /** The parts of a Service performed the tests need. */
    public record ServicePerformed(UUID id, long version) {}

    /** The id of a Visit. */
    private record Identified(UUID id) {}

    /** The version of a Visit. */
    private record Versioned(long version) {}
}
