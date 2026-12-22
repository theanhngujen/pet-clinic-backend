package vn.phsms.shared;

import org.jspecify.annotations.Nullable;

/** Text a person may leave out of a request, such as the note of an Appointment. */
public final class OptionalText {

    private OptionalText() {}

    /** This text without the spaces around it, or null when it is left out or blank. */
    public static @Nullable String strippedOrNull(@Nullable String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
