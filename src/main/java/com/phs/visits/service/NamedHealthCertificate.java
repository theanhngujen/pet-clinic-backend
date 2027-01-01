package com.phs.visits.service;

import com.phs.visits.entity.HealthCertificate;
import org.jspecify.annotations.Nullable;

/**
 * A Health Certificate with the current username of the Veterinarian who revoked it, which is null unless one did. The
 * names printed on it are its own, as they were when it was issued.
 */
public record NamedHealthCertificate(
        HealthCertificate healthCertificate, @Nullable String revokedByUsername) {}
