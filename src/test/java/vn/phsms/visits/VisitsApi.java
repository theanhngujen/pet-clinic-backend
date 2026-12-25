package vn.phsms.visits;

import static vn.phsms.support.StoredPhotos.photoOf;
import static vn.phsms.support.StoredPhotos.uploadTo;

import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.core.ParameterizedTypeReference;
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
    static final String ANESTHESIA_CONSENTS = VISIT + "/anesthesia-consents";
    static final String SURGERIES = VISIT + "/surgeries";
    static final String MICROCHIP_IMPLANTS = VISIT + "/microchip-implants";
    static final String HEALTH_CERTIFICATES = VISIT + "/health-certificates";
    static final String OWN_PET_VISITS = "/api/v1/customers/me/pets/{id}/visits";
    static final String OWN_PET_PRESCRIPTIONS = "/api/v1/customers/me/pets/{id}/prescriptions";
    static final String OWN_PET_VACCINATIONS = "/api/v1/customers/me/pets/{id}/vaccinations";
    static final String PET_VISITS = "/api/v1/pets/{id}/visits";
    static final String PET_VACCINATIONS = "/api/v1/pets/{id}/vaccinations";
    static final String OWN_PET_HEALTH_CERTIFICATES = "/api/v1/customers/me/pets/{id}/health-certificates";
    static final String PET_HEALTH_CERTIFICATES = "/api/v1/pets/{id}/health-certificates";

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
        return startVisit(staffMember, clinicId, petId, veterinarianId, false);
    }

    /** Starts an Emergency Visit and returns its id, failing the test if it is refused. */
    static UUID startEmergencyVisit(RestTestClient staffMember, UUID clinicId, UUID petId, UUID veterinarianId) {
        return startVisit(staffMember, clinicId, petId, veterinarianId, true);
    }

    private static UUID startVisit(
            RestTestClient staffMember, UUID clinicId, UUID petId, UUID veterinarianId, boolean emergency) {
        return requestStartVisit(staffMember, clinicId, petId, veterinarianId, emergency)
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
        return recordWeight(staffMember, visitId, weightKg, 0);
    }

    /** Records the weight at a Visit of this version and returns its new one, failing the test if refused. */
    static long recordWeight(RestTestClient staffMember, UUID visitId, double weightKg, long version) {
        return versionOf(requestRecordWeight(staffMember, visitId, weightKg, version));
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
        return versionOf(requestWriteMedicalRecord(veterinarian, visitId, medicalRecord(diagnosis, version)));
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

    static ResponseSpec requestConsentPhotoUpload(
            RestTestClient staffMember, UUID visitId, String contentType, long sizeBytes) {
        return staffMember
                .post()
                .uri(ANESTHESIA_CONSENTS + "/photo-uploads", visitId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("contentType", contentType, "sizeBytes", sizeBytes))
                .exchange();
    }

    /** Uploads the bytes as a JPEG photo of the paper signed for this Visit and returns the photo's id. */
    public static UUID uploadConsentPhoto(RestTestClient staffMember, UUID visitId, byte[] photo)
            throws IOException, InterruptedException {
        return uploadTo(requestConsentPhotoUpload(staffMember, visitId, "image/jpeg", photo.length), photo);
    }

    /** An Anesthesia Consent signed at this local date and time, such as {@code 2026-06-01T08:45}. */
    public static Map<String, Object> anesthesiaConsent(String signerName, String signedAt, UUID photoId) {
        return Map.of("signerName", signerName, "signedAt", signedAt, "photoId", photoId);
    }

    public static ResponseSpec requestRecordAnesthesiaConsent(
            RestTestClient staffMember, UUID visitId, Map<String, Object> anesthesiaConsent) {
        return staffMember
                .post()
                .uri(ANESTHESIA_CONSENTS, visitId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(anesthesiaConsent)
                .exchange();
    }

    /** Uploads a photo and records an Anesthesia Consent signed by this person at 08:45 on the first day of a test. */
    public static void recordAnesthesiaConsent(RestTestClient staffMember, UUID visitId, String signerName)
            throws IOException, InterruptedException {
        var photoId = uploadConsentPhoto(staffMember, visitId, photoOf("the paper signed by " + signerName));
        requestRecordAnesthesiaConsent(staffMember, visitId, anesthesiaConsent(signerName, "2026-06-01T08:45", photoId))
                .expectStatus()
                .isCreated();
    }

    /** The Anesthesia Consents of a Visit as this client reads them, failing the test if it cannot. */
    static List<AnesthesiaConsent> anesthesiaConsentsAt(RestTestClient staffMember, UUID visitId) {
        return requestAnesthesiaConsents(staffMember, visitId)
                .expectStatus()
                .isOk()
                .returnResult(new ParameterizedTypeReference<List<AnesthesiaConsent>>() {})
                .getResponseBody();
    }

    static ResponseSpec requestAnesthesiaConsents(RestTestClient staffMember, UUID visitId) {
        return staffMember.get().uri(ANESTHESIA_CONSENTS, visitId).exchange();
    }

    static ResponseSpec requestGoOnWithoutAnesthesiaConsent(RestTestClient staffMember, UUID visitId, String reason) {
        return requestGoOnWithoutAnesthesiaConsent(staffMember, visitId, Map.of("reason", reason));
    }

    static ResponseSpec requestGoOnWithoutAnesthesiaConsent(
            RestTestClient staffMember, UUID visitId, Map<String, Object> decision) {
        return staffMember
                .post()
                .uri(VISIT + "/go-on-without-anesthesia-consent", visitId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(decision)
                .exchange();
    }

    /**
     * Decides that an open Visit goes on without an Anesthesia Consent and returns the new version of the Visit,
     * failing the test if it is refused.
     */
    public static long goOnWithoutAnesthesiaConsent(RestTestClient veterinarian, UUID visitId, String reason) {
        return versionOf(requestGoOnWithoutAnesthesiaConsent(veterinarian, visitId, reason));
    }

    static ResponseSpec requestStartSurgery(RestTestClient staffMember, UUID visitId) {
        return staffMember.post().uri(SURGERIES, visitId).exchange();
    }

    /** Starts a Surgery at an open Visit and returns its id, failing the test if it is refused. */
    static UUID startSurgery(RestTestClient veterinarian, UUID visitId) {
        return requestStartSurgery(veterinarian, visitId)
                .expectStatus()
                .isCreated()
                .returnResult(Identified.class)
                .getResponseBody()
                .id();
    }

    /** Every text of a Surgery, with this description of what was done. */
    static Map<String, Object> surgeryTexts(String description) {
        return Map.of(
                "anesthetic", "Isoflurane 2%",
                "description", description,
                "aftercare", "Keep the wound dry for ten days");
    }

    static ResponseSpec requestFinishSurgery(
            RestTestClient staffMember, UUID visitId, UUID surgeryId, Map<String, Object> texts) {
        return staffMember
                .post()
                .uri(SURGERIES + "/{surgeryId}/finish", visitId, surgeryId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(texts)
                .exchange();
    }

    /** Finishes a Surgery with these texts, failing the test if it is refused. */
    static void finishSurgery(RestTestClient veterinarian, UUID visitId, UUID surgeryId, Map<String, Object> texts) {
        requestFinishSurgery(veterinarian, visitId, surgeryId, texts)
                .expectStatus()
                .isOk();
    }

    /** Replaces the texts of a finished Surgery with these, based on this version. */
    static ResponseSpec requestEditSurgery(
            RestTestClient staffMember, UUID visitId, UUID surgeryId, Map<String, Object> texts, long version) {
        var edit = new HashMap<>(texts);
        edit.put("version", version);
        return requestEditSurgery(staffMember, visitId, surgeryId, edit);
    }

    static ResponseSpec requestEditSurgery(
            RestTestClient staffMember, UUID visitId, UUID surgeryId, Map<String, Object> edit) {
        return staffMember
                .put()
                .uri(SURGERIES + "/{surgeryId}", visitId, surgeryId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(edit)
                .exchange();
    }

    /** Records a Microchip implanted at a Visit; {@code implant} holds its number, and why it replaces another. */
    public static ResponseSpec requestImplantMicrochip(
            RestTestClient staffMember, UUID visitId, Map<String, Object> implant) {
        return staffMember
                .post()
                .uri(MICROCHIP_IMPLANTS, visitId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(implant)
                .exchange();
    }

    /** Records a Microchip implanted at an open Visit of a Pet without one, failing the test if it is refused. */
    public static void implantMicrochip(RestTestClient veterinarian, UUID visitId, String number) {
        requestImplantMicrochip(veterinarian, visitId, Map.of("number", number))
                .expectStatus()
                .isCreated();
    }

    /** A Health Certificate for Japan with findings that expires on this date, as a Veterinarian enters it. */
    public static Map<String, Object> healthCertificate(String expiryDate) {
        return Map.of(
                "findings", "No clinical sign of contagious disease",
                "destinationCountry", "Japan",
                "expiryDate", expiryDate);
    }

    public static ResponseSpec requestIssueHealthCertificate(
            RestTestClient staffMember, UUID visitId, Map<String, Object> healthCertificate) {
        return staffMember
                .post()
                .uri(HEALTH_CERTIFICATES, visitId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(healthCertificate)
                .exchange();
    }

    /** Issues a Health Certificate at an open Visit that expires on this date, failing the test if it is refused. */
    static HealthCertificate issueHealthCertificate(RestTestClient veterinarian, UUID visitId, String expiryDate) {
        return requestIssueHealthCertificate(veterinarian, visitId, healthCertificate(expiryDate))
                .expectStatus()
                .isCreated()
                .returnResult(HealthCertificate.class)
                .getResponseBody();
    }

    static ResponseSpec requestRevokeHealthCertificate(
            RestTestClient staffMember, UUID visitId, UUID healthCertificateId, String reason) {
        return requestRevokeHealthCertificate(staffMember, visitId, healthCertificateId, Map.of("reason", reason));
    }

    static ResponseSpec requestRevokeHealthCertificate(
            RestTestClient staffMember, UUID visitId, UUID healthCertificateId, Map<String, Object> revocation) {
        return staffMember
                .post()
                .uri(HEALTH_CERTIFICATES + "/{healthCertificateId}/revoke", visitId, healthCertificateId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(revocation)
                .exchange();
    }

    /** Revokes a Health Certificate issued at this Visit, failing the test if it is refused. */
    static void revokeHealthCertificate(RestTestClient veterinarian, UUID visitId, HealthCertificate issued) {
        requestRevokeHealthCertificate(veterinarian, visitId, issued.id(), "Wrong expiry date")
                .expectStatus()
                .isOk();
    }

    static ResponseSpec requestPetHealthCertificates(RestTestClient staffMember, UUID petId) {
        return staffMember.get().uri(PET_HEALTH_CERTIFICATES, petId).exchange();
    }

    static ResponseSpec requestOwnPetHealthCertificates(RestTestClient customer, UUID petId) {
        return customer.get().uri(OWN_PET_HEALTH_CERTIFICATES, petId).exchange();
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

    /** The version of the Visit an accepted change answers with, failing the test if it was refused. */
    private static long versionOf(ResponseSpec change) {
        return change.expectStatus()
                .isOk()
                .returnResult(Versioned.class)
                .getResponseBody()
                .version();
    }

    /** The parts of a Service performed the tests need. */
    public record ServicePerformed(UUID id, long version) {}

    /** The parts of a Health Certificate the tests need. */
    record HealthCertificate(UUID id, String number, UUID servicePerformedId) {}

    /** The parts of an Anesthesia Consent the tests need. */
    record AnesthesiaConsent(
            String signerName, URI photoUrl, String recordedByUsername, Instant recordedAt, Instant replacedAt) {}

    /** The id of a Visit or a Surgery. */
    private record Identified(UUID id) {}

    /** The version of a Visit. */
    private record Versioned(long version) {}
}
