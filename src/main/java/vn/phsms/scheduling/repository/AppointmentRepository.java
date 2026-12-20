package vn.phsms.scheduling.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.scheduling.entity.Appointment;

public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {

    /** The Customer's Appointments whose Time Slot starts after {@code now}, earliest first. */
    List<Appointment> findByCustomerIdAndStartsAtAfterOrderByStartsAtAscIdAsc(UUID customerId, LocalDateTime now);

    /** A page of the Customer's Appointments whose Time Slot has started by {@code now}, latest first. */
    Page<Appointment> findByCustomerIdAndStartsAtLessThanEqualOrderByStartsAtDescIdDesc(
            UUID customerId, LocalDateTime now, Pageable page);
}
