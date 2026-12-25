package vn.phsms.customers.entity;

import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
import vn.phsms.shared.Sex;
import vn.phsms.shared.Species;

/**
 * What a Customer or Customer Service Staff say about a Pet when they add or edit it. Only the name and species are
 * required; the rest may be unknown at the front desk.
 */
public record PetDetails(
        String name,
        Species species,
        @Nullable String breed,
        @Nullable Sex sex,
        @Nullable LocalDate dateOfBirth) {}
