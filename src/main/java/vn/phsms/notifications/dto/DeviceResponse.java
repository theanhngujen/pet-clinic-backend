package vn.phsms.notifications.dto;

import java.util.UUID;
import vn.phsms.notifications.entity.Device;
import vn.phsms.notifications.entity.Language;

/** A registered device. The app keeps the {@code id} to unregister it on sign-out. */
public record DeviceResponse(UUID id, Language language) {

    public static DeviceResponse of(Device device) {
        return new DeviceResponse(device.id(), device.language());
    }
}
