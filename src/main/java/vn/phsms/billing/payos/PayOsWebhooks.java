package vn.phsms.billing.payos;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import vn.phsms.shared.DomainException;

/** Reads the webhooks PayOS sends about transfers, which anyone could send, so only their signature is trusted. */
@Component
public class PayOsWebhooks {

    private static final String SUCCESS = "00";

    private final PayOsSignatures signatures;

    PayOsWebhooks(PayOsSignatures signatures) {
        this.signatures = signatures;
    }

    /**
     * The transfer that the data of a webhook confirms; empty when it reports something else, such as a transfer that
     * failed. Fails with payos-signature-invalid unless PayOS signed exactly this data.
     */
    public Optional<ConfirmedTransfer> confirmedTransfer(Map<String, @Nullable Object> data, String signature) {
        if (!MessageDigest.isEqual(bytesOf(signatures.sign(data)), bytesOf(signature))) {
            throw new DomainException(
                    "payos-signature-invalid",
                    HttpStatus.BAD_REQUEST,
                    "The signature is not one of PayOS for this data");
        }
        return SUCCESS.equals(data.get("code"))
                        && data.get("orderCode") instanceof Number orderCode
                        && data.get("amount") instanceof Number amount
                ? Optional.of(new ConfirmedTransfer(orderCode.longValue(), amount.longValue()))
                : Optional.empty();
    }

    private static byte[] bytesOf(String signature) {
        return signature.getBytes(StandardCharsets.UTF_8);
    }
}
