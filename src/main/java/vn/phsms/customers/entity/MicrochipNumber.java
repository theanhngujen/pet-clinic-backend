package vn.phsms.customers.entity;

import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import vn.phsms.shared.DomainException;

/**
 * The number of a Microchip, as the scanner shows it: exactly 15 digits, with nothing between or around them. Any other
 * text fails with invalid-microchip-number. Never logged.
 *
 * @param digits its 15 digits
 */
public record MicrochipNumber(String digits) {

    private static final Pattern FIFTEEN_DIGITS = Pattern.compile("[0-9]{15}");

    public MicrochipNumber {
        if (!FIFTEEN_DIGITS.matcher(digits).matches()) {
            // The text is left out of the message: problem details are logged.
            throw new DomainException(
                    "invalid-microchip-number", HttpStatus.BAD_REQUEST, "A Microchip number has exactly 15 digits");
        }
    }
}
