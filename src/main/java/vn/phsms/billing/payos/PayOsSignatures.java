package vn.phsms.billing.payos;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Signs data as PayOS documents for payment requests, with the checksum key only PayOS and we know. */
@Component
class PayOsSignatures {

    private static final String ALGORITHM = "HmacSHA256";

    private final SecretKeySpec key;

    PayOsSignatures(PayOsSettings settings) {
        this.key = new SecretKeySpec(settings.checksumKey().getBytes(StandardCharsets.UTF_8), ALGORITHM);
    }

    /** The signature of these fields: of {@code name=value} for each, by name, with an empty value for null. */
    String sign(Map<String, ? extends @Nullable Object> fields) {
        var signed = new TreeMap<>(fields)
                .entrySet().stream()
                        .map(field -> field.getKey() + "=" + (field.getValue() == null ? "" : field.getValue()))
                        .collect(Collectors.joining("&"));
        try {
            var mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal(signed.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot sign data for PayOS", e);
        }
    }
}
