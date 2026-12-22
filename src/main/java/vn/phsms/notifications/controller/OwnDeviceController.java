package vn.phsms.notifications.controller;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.notifications.dto.DeviceResponse;
import vn.phsms.notifications.dto.RegisterDeviceRequest;
import vn.phsms.notifications.service.DeviceService;
import vn.phsms.shared.CurrentActor;

/** The device the signed-in Customer gets notifications on. */
@RestController
@RequestMapping("/api/v1/customers/me/devices")
class OwnDeviceController {

    private final DeviceService devices;
    private final CurrentActor currentActor;

    OwnDeviceController(DeviceService devices, CurrentActor currentActor) {
        this.devices = devices;
        this.currentActor = currentActor;
    }

    /** Called after sign-in, and again when Firebase renews the push token or the app changes its language. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER')")
    DeviceResponse register(@Valid @RequestBody RegisterDeviceRequest request) {
        return DeviceResponse.of(devices.register(currentActor.get().id(), request.pushToken(), request.language()));
    }

    /** Called before sign-out. It succeeds as well when the device is not registered any more. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('CUSTOMER')")
    void unregister(@PathVariable UUID id) {
        devices.unregister(currentActor.get().id(), id);
    }
}
