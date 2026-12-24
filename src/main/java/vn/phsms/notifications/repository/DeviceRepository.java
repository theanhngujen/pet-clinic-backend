package vn.phsms.notifications.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import vn.phsms.notifications.entity.Device;

public interface DeviceRepository extends JpaRepository<Device, UUID> {

    /**
     * Lets one registration at a time go on until its transaction ends, since two at once for the same Customer or push
     * token would both add a device. Reading devices and unregistering them never waits long: a registration is short.
     */
    @Modifying
    @Query(value = "lock table notifications.device in share row exclusive mode", nativeQuery = true)
    void lockForRegistration();

    Optional<Device> findByCustomerId(UUID customerId);

    /** The ids of those of these Customers who have a device, so notifications can reach them. */
    @Query("select device.customerId from Device device where device.customerId in :customerIds")
    Set<UUID> findCustomerIdsWithDevice(Collection<UUID> customerIds);

    /** Deletes the device of this Customer and the one with this push token, whoever registered it. */
    @Modifying
    @Query("delete from Device device where device.customerId = :customerId or device.pushToken = :pushToken")
    void deleteOfCustomerOrWithPushToken(UUID customerId, String pushToken);

    /**
     * Deletes the device of this Customer if they registered it before {@code end}, and returns how many were deleted.
     */
    @Modifying
    @Query("delete from Device device where device.customerId = :customerId and device.registeredAt < :end")
    int deleteOfCustomerRegisteredBefore(UUID customerId, Instant end);

    @Modifying
    @Query("delete from Device device where device.pushToken = :pushToken")
    void deleteWithPushToken(String pushToken);

    /** Deletes the device with this id if it is this Customer's, and returns how many were deleted. */
    @Modifying
    @Query("delete from Device device where device.id = :id and device.customerId = :customerId")
    int deleteOfCustomer(UUID customerId, UUID id);
}
