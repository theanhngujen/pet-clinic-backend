package vn.phsms.notifications.service;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import vn.phsms.customers.CustomerAccountClosed;

/** Stops notifications to the device of a Customer Account that was closed. */
@Component
class ClosedAccountListener {

    private final DeviceService devices;

    ClosedAccountListener(DeviceService devices) {
        this.devices = devices;
    }

    @ApplicationModuleListener
    void on(CustomerAccountClosed event) {
        devices.forgetRegisteredBefore(event.customerId(), event.closedAt());
    }
}
