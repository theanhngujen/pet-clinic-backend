package vn.phsms.visits.dto;

import java.time.Instant;
import java.util.UUID;
import vn.phsms.visits.entity.ServicePerformed;

/**
 * A Service performed that was just removed from its Visit, with the id of the staff member who removed it and when.
 * Only the answer to the removal shows it: nothing lists removed ones.
 */
public record RemovedServiceResponse(
        UUID id, UUID visitId, UUID serviceId, String serviceName, UUID removedBy, Instant removedAt) {

    public static RemovedServiceResponse of(ServicePerformed removed) {
        return new RemovedServiceResponse(
                removed.id(),
                removed.visitId(),
                removed.serviceId(),
                removed.serviceName(),
                removed.removedBy().orElseThrow(),
                removed.removedAt().orElseThrow());
    }
}
