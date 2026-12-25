package vn.phsms.customers.service;

import vn.phsms.customers.entity.EarlierMicrochipNumber;

/** An earlier Microchip number with the current username of the staff member who corrected or replaced it. */
public record NamedEarlierMicrochipNumber(EarlierMicrochipNumber earlierNumber, String replacedByUsername) {}
