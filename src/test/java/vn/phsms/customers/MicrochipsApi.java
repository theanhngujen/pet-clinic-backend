package vn.phsms.customers;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/** Requests to the endpoints of the Microchip of a Pet that several tests share. */
public final class MicrochipsApi {

    public static final String PETS = "/api/v1/pets";
    static final String MICROCHIP = PetsApi.PET + "/microchip";

    /** Counts up from a random start, so numbers never repeat within a test run and rarely across runs. */
    private static final AtomicLong NEXT_MICROCHIP_NUMBER =
            new AtomicLong(ThreadLocalRandom.current().nextLong(900_000_000_000L));

    private MicrochipsApi() {}

    /** A Microchip number that no other test uses: no two active Pets of the shared test database have the same. */
    public static String uniqueMicrochipNumber() {
        return "941" + String.format("%012d", NEXT_MICROCHIP_NUMBER.getAndIncrement());
    }

    public static ResponseSpec requestRecordMicrochip(
            RestTestClient client, UUID petId, Map<String, Object> microchip) {
        return client.post()
                .uri(MICROCHIP, petId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(microchip)
                .exchange();
    }

    /** Records the Microchip with this number for the Pet, failing the test if it is refused. */
    public static void recordMicrochip(RestTestClient staffMember, UUID petId, String number) {
        requestRecordMicrochip(staffMember, petId, Map.of("number", number))
                .expectStatus()
                .isCreated();
    }

    static ResponseSpec requestCorrectMicrochipNumber(
            RestTestClient client, UUID petId, Map<String, Object> correctNumber) {
        return client.post()
                .uri(MICROCHIP + "/correct", petId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(correctNumber)
                .exchange();
    }

    /** Gives the Microchip of the Pet its correct number, failing the test if it is refused. */
    public static void correctMicrochipNumber(RestTestClient staffMember, UUID petId, String number) {
        requestCorrectMicrochipNumber(
                        staffMember,
                        petId,
                        Map.of(
                                "number",
                                number,
                                "reason",
                                "Mistyped",
                                "version",
                                PetsApi.versionOf(staffMember, petId)))
                .expectStatus()
                .isOk();
    }

    public static ResponseSpec requestEarlierMicrochipNumbers(RestTestClient client, UUID petId) {
        return client.get().uri(MICROCHIP + "/earlier-numbers", petId).exchange();
    }

    /** Searches the Pets by the number of the Microchip they carry now. */
    public static ResponseSpec requestPetsWithMicrochip(RestTestClient client, String number) {
        return client.get()
                .uri(uri -> uri.path(PETS).queryParam("microchipNumber", number).build())
                .exchange();
    }
}
