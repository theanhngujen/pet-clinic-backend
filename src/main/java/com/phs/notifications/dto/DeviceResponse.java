package com.phs.notifications.dto;

import com.phs.notifications.entity.Device;
import com.phs.notifications.entity.Language;
import java.util.UUID;

/** A registered device. The app keeps the {@code id} to unregister it on sign-out. */
public record DeviceResponse(UUID id, Language language) {

    public static DeviceResponse of(Device device) {
        return new DeviceResponse(device.id(), device.language());
    }
}
