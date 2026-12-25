package vn.phsms.customers.dto;

import java.time.Instant;
import java.util.UUID;
import vn.phsms.customers.service.NamedEarlierMicrochipNumber;

/**
 * A number a Pet's Microchip had on record until it was corrected, or until an implant replaced the Microchip, as staff
 * see it: who did, when and why.
 */
public record EarlierMicrochipNumberResponse(
        String number, UUID replacedBy, String replacedByUsername, Instant replacedAt, String reason) {

    public static EarlierMicrochipNumberResponse of(NamedEarlierMicrochipNumber named) {
        var earlierNumber = named.earlierNumber();
        return new EarlierMicrochipNumberResponse(
                earlierNumber.number().digits(),
                earlierNumber.replacedBy(),
                named.replacedByUsername(),
                earlierNumber.replacedAt(),
                earlierNumber.reason());
    }
}
