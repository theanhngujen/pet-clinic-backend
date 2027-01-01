package com.phs.visits.service;

import com.phs.visits.entity.AnesthesiaConsent;
import java.net.URI;

/**
 * An Anesthesia Consent with the current username of the staff member who recorded it and a short-lived URL to read the
 * photo of the signed paper from.
 */
public record ReadableAnesthesiaConsent(AnesthesiaConsent anesthesiaConsent, String recordedByUsername, URI photoUrl) {}
