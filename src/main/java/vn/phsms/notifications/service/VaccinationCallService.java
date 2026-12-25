package vn.phsms.notifications.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.customers.CustomersFacade;
import vn.phsms.notifications.repository.DeviceRepository;
import vn.phsms.shared.Actor;
import vn.phsms.shared.ClinicTime;
import vn.phsms.visits.DueVaccination;
import vn.phsms.visits.VisitsFacade;

/** The Customers whom staff phone about a Next Due Date, since a reminder cannot reach them. */
@Service
public class VaccinationCallService {

    /** How far ahead staff call: earlier than the reminder in the app, so a Clinic that is closed misses no one. */
    private static final int DAYS_AHEAD = 7;

    private final VisitsFacade visits;
    private final CustomersFacade customers;
    private final DeviceRepository devices;
    private final Clock clock;

    VaccinationCallService(VisitsFacade visits, CustomersFacade customers, DeviceRepository devices, Clock clock) {
        this.visits = visits;
        this.customers = customers;
        this.devices = devices;
        this.clock = clock.withZone(ClinicTime.ZONE);
    }

    /**
     * The Vaccinations given at this staff member's Clinic whose Next Due Date is today or within a week, for the
     * active Pets of Customers without a device, earliest due first. Fails as {@link Actor#requireClinic} does when the
     * Clinic is another one.
     */
    @Transactional(readOnly = true)
    public List<VaccinationCall> atClinic(Actor staffMember, UUID clinicId) {
        staffMember.requireClinic(clinicId);
        var today = LocalDate.now(clock);
        var dueAtClinic = visits.vaccinationsDue(today, today.plusDays(DAYS_AHEAD)).stream()
                .filter(vaccination -> vaccination.clinicId().equals(clinicId))
                .toList();
        var customerIds =
                dueAtClinic.stream().map(DueVaccination::customerId).distinct().toList();
        var customerIdsWithDevice = devices.findCustomerIdsWithDevice(customerIds);
        var customerNames = customers.customerNames(customerIds);
        var phoneNumbers = customers.phoneNumbers(customerIds);
        var activePetNames = customers.activePetNames(
                dueAtClinic.stream().map(DueVaccination::petId).toList());
        return dueAtClinic.stream()
                .filter(vaccination -> !customerIdsWithDevice.contains(vaccination.customerId()))
                .filter(vaccination -> activePetNames.containsKey(vaccination.petId()))
                .map(vaccination -> new VaccinationCall(
                        vaccination,
                        customerNames.get(vaccination.customerId()),
                        phoneNumbers.get(vaccination.customerId()),
                        activePetNames.get(vaccination.petId())))
                .toList();
    }
}
