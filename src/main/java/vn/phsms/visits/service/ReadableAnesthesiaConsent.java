package vn.phsms.visits.service;

import java.net.URI;
import vn.phsms.visits.entity.AnesthesiaConsent;

/**
 * An Anesthesia Consent with the current username of the staff member who recorded it and a short-lived URL to read the
 * photo of the signed paper from.
 */
public record ReadableAnesthesiaConsent(AnesthesiaConsent anesthesiaConsent, String recordedByUsername, URI photoUrl) {}
