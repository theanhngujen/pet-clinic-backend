package vn.phsms.customers.entity;

import java.util.Arrays;
import org.springframework.http.HttpStatus;
import vn.phsms.shared.DomainException;

/** The species of a Pet: the chain serves only dogs and cats. */
public enum Species {
    DOG,
    CAT;

    /** The species with this name, {@code DOG} or {@code CAT}; fails with species-not-supported for any other. */
    public static Species parse(String name) {
        return Arrays.stream(values())
                .filter(species -> species.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new DomainException(
                        "species-not-supported", HttpStatus.BAD_REQUEST, "Only dogs (DOG) and cats (CAT) are served"));
    }
}
