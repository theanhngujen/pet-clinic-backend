package com.phs.customers;

import com.phs.shared.Sex;
import com.phs.shared.Species;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * What a Health Certificate says about a Pet and its Customer, as they are on record now. {@code breed}, {@code sex},
 * {@code dateOfBirth} and {@code customerAddress} are null until given, and {@code microchipNumber} while the Pet has
 * no Microchip on record. The phone number is in E.164 form. Never logged, as it holds that and the Microchip number.
 */
public record PetToCertify(
        String name,
        Species species,
        @Nullable String breed,
        @Nullable Sex sex,
        @Nullable LocalDate dateOfBirth,
        @Nullable String microchipNumber,
        String customerName,
        String customerPhoneNumber,
        @Nullable String customerAddress) {}
