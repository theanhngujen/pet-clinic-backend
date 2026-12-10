package vn.phsms.identity.internal;

import java.time.ZoneOffset;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import vn.phsms.api.AuthApi;
import vn.phsms.api.model.OtpConfirmRequest;
import vn.phsms.api.model.RegisterRequest;
import vn.phsms.api.model.VerificationChallenge;
import vn.phsms.shared.ConflictException;
import vn.phsms.shared.RuleViolationException;
import vn.phsms.shared.ValidationException;

/** Implements the generated contract interface (ADR-004). Operations of later slices answer 501. */
@RestController
class AuthController implements AuthApi {

    private final RegistrationService registration;

    AuthController(RegistrationService registration) {
        this.registration = registration;
    }

    private static String clientIp() {
        return ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest().getRemoteAddr();
    }

    @Override
    public ResponseEntity<VerificationChallenge> register(RegisterRequest body, String acceptLanguage) {
        String locale = body.getLocale() == null ? "vi-VN" : body.getLocale().getValue();
        var challenge = registration.register(new RegistrationService.Registration(body.getDisplayName(), body.getPhone(),
                body.getEmail(), body.getPassword(), body.getPrivacyNoticeVersion(), locale, clientIp()));
        var dto = new VerificationChallenge(challenge.id(), VerificationChallenge.ChannelEnum.SMS,
                challenge.expiresAt().atOffset(ZoneOffset.UTC))
                .resendAvailableAt(challenge.resendAvailableAt().atOffset(ZoneOffset.UTC));
        return ResponseEntity.status(HttpStatus.CREATED).body(dto);
    }

    @Override
    public ResponseEntity<Void> confirmVerification(UUID challengeId, OtpConfirmRequest body) {
        if (challengeId.version() != 7) {
            throw new ValidationException();
        }
        RegistrationService.Outcome outcome;
        try {
            outcome = registration.confirm(challengeId, body.getCode(), clientIp());
        } catch (DuplicateKeyException e) {
            // Safety net for BR-DAT-012 if a write path ever bypasses the destination lock.
            throw new ConflictException("DUPLICATE");
        }
        return switch (outcome) {
            case VERIFIED -> ResponseEntity.noContent().build();
            case INVALID -> throw new RuleViolationException("OTP_INVALID", null);
            case EXPIRED -> throw new RuleViolationException("OTP_EXPIRED", null);
            case ATTEMPTS_EXCEEDED -> throw new RuleViolationException("OTP_ATTEMPTS_EXCEEDED", null);
            case DUPLICATE -> throw new ConflictException("DUPLICATE");
        };
    }
}
