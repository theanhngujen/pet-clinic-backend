package com.phs.customers.service;

import com.phs.customers.entity.EarlierMicrochipNumber;

/** An earlier Microchip number with the current username of the staff member who corrected or replaced it. */
public record NamedEarlierMicrochipNumber(EarlierMicrochipNumber earlierNumber, String replacedByUsername) {}
