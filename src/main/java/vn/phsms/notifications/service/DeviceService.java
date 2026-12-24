package vn.phsms.notifications.service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.customers.CustomersFacade;
import vn.phsms.notifications.entity.Device;
import vn.phsms.notifications.entity.Language;
import vn.phsms.notifications.repository.DeviceRepository;

/** The devices Customers get notifications on. */
@Service
public class DeviceService {

    private static final Logger log = LoggerFactory.getLogger(DeviceService.class);

    private final DeviceRepository devices;
    private final CustomersFacade customers;
    private final Clock clock;

    DeviceService(DeviceRepository devices, CustomersFacade customers, Clock clock) {
        this.devices = devices;
        this.customers = customers;
        this.clock = clock;
    }

    /**
     * Registers the device with this push token for the Customer of this Customer Account, whose notifications are
     * written in this language from now on. It replaces the device they had, and is no longer the device of a Customer
     * who was signed in on it before. Registering their current device again only reports its language.
     */
    @Transactional
    public Device register(UUID customerAccountId, String pushToken, Language language) {
        // Held, so the account is not closed meanwhile: forgetting its device would miss the one registered here.
        var customerId = customers.holdCustomerOf(customerAccountId);
        devices.lockForRegistration();
        var current = devices.findByCustomerId(customerId)
                .filter(device -> device.pushToken().equals(pushToken));
        if (current.isPresent()) {
            current.get().registerAgain(language, clock.instant());
            return current.get();
        }
        devices.deleteOfCustomerOrWithPushToken(customerId, pushToken);
        var registered = devices.saveAndFlush(Device.register(customerId, pushToken, language, clock.instant()));
        log.info("Customer {} registered Device {}", customerId, registered.id());
        return registered;
    }

    /**
     * Forgets the device this Customer registered before {@code end}, when their Customer Account was closed: it may be
     * somebody else's. One they registered since, signed in with their new phone number, stays.
     */
    @Transactional
    public void forgetRegisteredBefore(UUID customerId, Instant end) {
        var forgotten = devices.deleteOfCustomerRegisteredBefore(customerId, end);
        log.info("Forgot {} devices of Customer {}", forgotten, customerId);
    }

    /**
     * Unregisters this device of the Customer of this Customer Account. Does nothing when it is not registered any more
     * or is another Customer's, so signing out on a device that was replaced keeps the current one.
     */
    @Transactional
    public void unregister(UUID customerAccountId, UUID id) {
        var customerId = customers.customerIdOf(customerAccountId);
        if (devices.deleteOfCustomer(customerId, id) > 0) {
            log.info("Customer {} unregistered Device {}", customerId, id);
        }
    }
}
