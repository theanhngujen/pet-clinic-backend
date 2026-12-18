package vn.phsms.customers.entity;

import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import vn.phsms.shared.DomainException;

/**
 * A Customer's phone number in E.164 form, such as {@code +84901234567}: the one form stored and compared, so that
 * every way staff or Firebase write the same number matches the same Customer (ADR 0001).
 *
 * @param e164 the number in E.164 form
 */
public record PhoneNumber(String e164) {

    private static final String VIETNAM = "84";
    /** Separators people write between groups of digits. */
    private static final Pattern SEPARATORS = Pattern.compile("[\\s.\\-()]");

    private static final Pattern DIGITS = Pattern.compile("[0-9]+");
    /** E.164 allows at most 15 digits, country code included. */
    private static final Pattern E164 = Pattern.compile("\\+[1-9][0-9]{7,14}");
    /** A Vietnamese national significant number: 9 digits for mobiles, 10 for landlines. */
    private static final Pattern VIETNAMESE = Pattern.compile("\\+84[1-9][0-9]{8,9}");

    /** Only E.164 numbers; read any other form with {@link #parse(String)}. */
    public PhoneNumber {
        if (!E164.matcher(e164).matches()) {
            throw new IllegalArgumentException("A PhoneNumber is in E.164 form; read other forms with parse");
        }
    }

    /**
     * Reads a phone number as staff or Firebase write it: in E.164 form ({@code +84 90 123 4567}), with the
     * international prefix ({@code 0084...}), in Vietnamese national form ({@code 0901 234 567}), or with the country
     * code but no plus sign ({@code 84901234567}), which is also how a plus sign arrives when a query string leaves it
     * unencoded. A trunk 0 after the country code ({@code +84 (0) 90...}) is dropped. Spaces, dots, hyphens and
     * parentheses between digits are ignored. Fails with invalid-phone-number for
     * anything else.
     */
    public static PhoneNumber parse(String written) {
        var compact = SEPARATORS.matcher(written).replaceAll("");
        String international;
        if (compact.startsWith("+")) {
            international = compact.substring(1);
        } else if (compact.startsWith("00")) {
            international = compact.substring(2);
        } else if (compact.startsWith("0")) {
            international = VIETNAM + compact.substring(1);
        } else if (compact.startsWith(VIETNAM)) {
            international = compact;
        } else {
            throw invalid();
        }
        if (!DIGITS.matcher(international).matches()) {
            throw invalid();
        }
        if (international.startsWith(VIETNAM + "0")) {
            // The national trunk prefix some write after the country code, as in +84 (0) 90 123 4567.
            international = VIETNAM + international.substring(VIETNAM.length() + 1);
        }
        var e164 = "+" + international;
        var valid = international.startsWith(VIETNAM)
                ? VIETNAMESE.matcher(e164).matches()
                : E164.matcher(e164).matches();
        if (!valid) {
            throw invalid();
        }
        return new PhoneNumber(e164);
    }

    /** The number is left out of the message: problem details are logged. */
    private static DomainException invalid() {
        return new DomainException(
                "invalid-phone-number",
                HttpStatus.BAD_REQUEST,
                "The phone number must be a Vietnamese number such as 0901 234 567, or an international one led by +");
    }
}
