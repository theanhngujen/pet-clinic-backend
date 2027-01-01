package com.phs.notifications.dto;

import com.phs.notifications.entity.Language;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The push token Firebase Cloud Messaging gave the app on this device, and the language the app is set to. */
public record RegisterDeviceRequest(
        @NotNull @Size(max = 1024) @Pattern(regexp = PRINTABLE_ASCII)
        String pushToken,

        @NotNull Language language) {

    /** The characters of a push token: at least one, and no spaces. */
    private static final String PRINTABLE_ASCII = "[!-~]+";
}
