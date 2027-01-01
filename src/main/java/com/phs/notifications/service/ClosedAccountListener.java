package com.phs.notifications.service;

import com.phs.customers.CustomerAccountClosed;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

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
