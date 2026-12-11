package vn.phsms.identity.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import vn.phsms.api.AuthApi;
import vn.phsms.api.model.ActiveContext;
import vn.phsms.api.model.LoginRequest;
import vn.phsms.api.model.OtpConfirmRequest;
import vn.phsms.api.model.RegisterRequest;
import vn.phsms.api.model.TokenResponse;
import vn.phsms.api.model.VerificationChallenge;
import vn.phsms.identity.internal.session.SessionGrant;
import vn.phsms.identity.internal.session.Sessions;
import vn.phsms.shared.ConflictException;
import vn.phsms.shared.RuleViolationException;
import vn.phsms.shared.UnauthenticatedException;
import vn.phsms.shared.ValidationException;

/** Implements the generated contract interface (ADR-004). Operations of later slices answer 501. */
@RestController
class AuthController implements AuthApi {

    private final RegistrationService registration;
    private final SignInService signIn;
    private final Sessions sessions;
    private final Clock clock;

    AuthController(RegistrationService registration, SignInService signIn, Sessions sessions, Clock clock) {
        this.registration = registration;
        this.signIn = signIn;
        this.sessions = sessions;
        this.clock = clock;
    }

    private static HttpServletRequest request() {
        return ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
    }

    private static HttpServletResponse response() {
        return ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getResponse();
    }

    private static String clientIp() {
        return request().getRemoteAddr();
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

    @Override
    public ResponseEntity<TokenResponse> login(LoginRequest body) {
        var result = signIn.login(new SignInService.LoginAttempt(body.getIdentifier(), body.getPassword(), clientIp(),
                request().getHeader(HttpHeaders.USER_AGENT)));
        return switch (result) {
            case SignInService.Result.SignedIn s -> tokens(s.grant());
            case SignInService.Result.InvalidCredentials i -> throw new UnauthenticatedException("INVALID_CREDENTIALS");
            case SignInService.Result.Locked l -> throw new UnauthenticatedException("ACCOUNT_LOCKED", l.retryAfter());
        };
    }

    @Override
    public ResponseEntity<TokenResponse> refreshToken(String csrf) {
        return switch (sessions.refresh(RefreshCookie.read(request()))) {
            case Sessions.Result.Accepted<SessionGrant> a -> tokens(a.value());
            case Sessions.Result.Rejected<SessionGrant> r ->
                    throw clearingCookie(new UnauthenticatedException(SessionProblemCodes.of(r.reason())));
        };
    }

    /** Idempotent: without a cookie, or for an ended session, the answer is the same 204 (SDS 04 FI-08). */
    @Override
    public ResponseEntity<Void> logout(String csrf) {
        sessions.end(RefreshCookie.read(request()));
        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, RefreshCookie.clear())
                .build();
    }

    /** A refresh cookie that no longer works is removed from the browser. */
    private static RuntimeException clearingCookie(RuntimeException e) {
        response().addHeader(HttpHeaders.SET_COOKIE, RefreshCookie.clear());
        return e;
    }

    /** 200 with the access token in the body and the refresh token only in the cookie (SDS 04 FI-01). */
    private ResponseEntity<TokenResponse> tokens(SessionGrant grant) {
        var context = new ActiveContext(ActiveContext.TypeEnum.fromValue(grant.contextType().name()));
        var body = new TokenResponse(grant.accessToken(), TokenResponse.TokenTypeEnum.BEARER,
                secondsUntil(grant.accessExpiresAt()), context);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, RefreshCookie.set(grant.refreshToken(), grant.refreshExpiresAt(), clock))
                .body(body);
    }

    /** {@code expires_in}, rounded up so a token minted a moment ago still reports its full lifetime. */
    private int secondsUntil(Instant expiresAt) {
        long millis = Duration.between(clock.instant(), expiresAt).toMillis();
        return (int) Math.max(0, (millis + 999) / 1000);
    }
}
