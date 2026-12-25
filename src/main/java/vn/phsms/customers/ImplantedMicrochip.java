package vn.phsms.customers;

import java.time.LocalDate;
import java.util.UUID;

/**
 * A Microchip implanted in a Pet at a Visit, on this local date in Asia/Ho_Chi_Minh. Its {@code number}, and so the
 * whole record, is never logged.
 */
public record ImplantedMicrochip(UUID visitId, UUID petId, String number, LocalDate implantedOn) {}
