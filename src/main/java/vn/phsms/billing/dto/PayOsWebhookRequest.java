package vn.phsms.billing.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * What PayOS sends about a transfer: https://payos.vn/docs/du-lieu-tra-ve/webhook/. {@code data} keeps every field,
 * also one PayOS adds later, because the signature covers them all; the fields beside it are not signed, so they are
 * ignored.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PayOsWebhookRequest(
        @NotNull Map<String, @Nullable Object> data,
        @NotNull String signature) {}
