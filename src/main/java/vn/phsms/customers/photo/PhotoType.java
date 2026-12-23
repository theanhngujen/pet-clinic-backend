package vn.phsms.customers.photo;

import java.util.Arrays;
import org.springframework.http.HttpStatus;
import vn.phsms.shared.DomainException;

/** The image types accepted as a Pet's photo. SVG is not one: it can carry scripts. */
public enum PhotoType {
    JPEG("image/jpeg"),
    PNG("image/png"),
    WEBP("image/webp");

    private final String contentType;

    PhotoType(String contentType) {
        this.contentType = contentType;
    }

    /** The type with this content type, such as {@code image/jpeg}; fails with photo-type-not-supported for others. */
    public static PhotoType parse(String contentType) {
        return Arrays.stream(values())
                .filter(type -> type.contentType.equals(contentType))
                .findFirst()
                .orElseThrow(() -> new DomainException(
                        "photo-type-not-supported",
                        HttpStatus.BAD_REQUEST,
                        "A photo is a JPEG (image/jpeg), PNG (image/png) or WebP (image/webp) image"));
    }

    String contentType() {
        return contentType;
    }
}
