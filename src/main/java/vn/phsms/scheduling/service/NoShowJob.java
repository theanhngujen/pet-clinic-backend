package vn.phsms.scheduling.service;

import java.time.Clock;
import java.time.LocalDateTime;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.phsms.scheduling.entity.Appointment;
import vn.phsms.scheduling.repository.AppointmentRepository;
import vn.phsms.scheduling.repository.SlotUsageRepository;
import vn.phsms.shared.ClinicTime;
import vn.phsms.shared.JobsDatabase;

/**
 * Marks the Appointments still Booked 30 minutes after their Time Slot started as No-Shows, every minute, and frees
 * their places in the Time Slot.
 */
@Component
class NoShowJob {

    private static final Logger log = LoggerFactory.getLogger(NoShowJob.class);

    private final AppointmentRepository appointments;
    private final SlotUsageRepository slotUsages;
    private final TransactionTemplate transaction;
    private final Clock clock;

    NoShowJob(
            @JobsDatabase JpaRepositoryFactory repositories,
            @JobsDatabase PlatformTransactionManager transactionManager,
            Clock clock) {
        this.appointments = repositories.getRepository(AppointmentRepository.class);
        this.slotUsages = repositories.getRepository(SlotUsageRepository.class);
        this.transaction = new TransactionTemplate(transactionManager);
        this.clock = clock.withZone(ClinicTime.ZONE);
    }

    @Scheduled(initialDelayString = "${phsms.jobs.initial-delay}", fixedDelayString = "PT1M")
    @SchedulerLock(name = "mark-no-shows")
    void markNoShows() {
        var now = LocalDateTime.now(clock);
        transaction.executeWithoutResult(_ -> {
            for (var appointment : appointments.findLockedBookedStartedBy(Appointment.latestNoShowStart(now))) {
                appointment.markNoShow(now);
                slotUsages.freePlace(
                        appointment.clinicId(),
                        appointment.serviceCategoryId(),
                        appointment.timeSlot().startsAt());
                log.info("Marked Appointment {} as a No-Show", appointment.id());
            }
        });
    }
}
