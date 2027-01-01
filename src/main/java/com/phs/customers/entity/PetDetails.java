package com.phs.customers.entity;

import com.phs.shared.Sex;
import com.phs.shared.Species;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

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
