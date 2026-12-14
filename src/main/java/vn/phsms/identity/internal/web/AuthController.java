package vn.phsms.identity.internal.web;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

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
import vn.phsms.api.model.PasswordResetConfirmRequest;
import vn.phsms.api.model.PasswordResetRequest;
import vn.phsms.api.model.RegisterRequest;
import vn.phsms.api.model.StepUpRequest;
import vn.phsms.api.model.TokenResponse;
import vn.phsms.api.model.TwoFactorChallenge;
import vn.phsms.api.model.TwoFactorRequest;
import vn.phsms.api.model.VerificationChallenge;
import vn.phsms.identity.internal.otp.OtpChallenges;
import vn.phsms.identity.internal.recovery.PasswordRecoveryService;
import vn.phsms.identity.internal.registration.RegistrationService;
import vn.phsms.identity.internal.session.SessionGrant;
import vn.phsms.identity.internal.session.Sessions;
import vn.phsms.identity.internal.signin.SignInService;
import vn.phsms.identity.internal.twofactor.TwoFactor;
import vn.phsms.shared.ForbiddenException;
import vn.phsms.shared.ConflictException;
import vn.phsms.shared.RuleViolationException;
import vn.phsms.shared.UnauthenticatedException;
import vn.phsms.shared.ValidationException;

/** Implements the generated contract interface (ADR-004). Operations of later slices answer 501. */
@RestController
class AuthController implements AuthApi {

    private final RegistrationService registration;
    private final SignInService signIn;
    private final PasswordRecoveryService recovery;
    private final Sessions sessions;
    private final Clock clock;

    AuthController(RegistrationService registration, SignInService signIn, PasswordRecoveryService recovery,
                   Sessions sessions, Clock clock) {
        this.registration = registration;
        this.signIn = signIn;
        this.recovery = recovery;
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
        return switch (registration.confirm(challengeId, body.getCode(), clientIp())) {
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
        return signedIn(result);
    }

    @Override
    public ResponseEntity<TokenResponse> completeTwoFactor(TwoFactorRequest body) {
        TwoFactor.Method method = switch (body.getMethod()) {
            case TOTP -> TwoFactor.Method.TOTP;
            case RECOVERY_CODE -> TwoFactor.Method.RECOVERY_CODE;
            // Not offered in the 202 answer: the organization 2FA policy that allows them is not built yet.
            case SMS_OTP, EMAIL_OTP -> null;
        };
        if (method == null) {
            throw new UnauthenticatedException("INVALID_CREDENTIALS");
        }
        return signedIn(signIn.completeSecondFactor(new SignInService.SecondFactorAttempt(body.getChallengeId(), method,
                body.getCode(), clientIp(), request().getHeader(HttpHeaders.USER_AGENT))));
    }

    /** 200 with tokens, or 202 with the second-factor challenge (SDS 04 FI-02); no cookie before the second factor. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private ResponseEntity<TokenResponse> signedIn(SignInService.Result result) {
        return switch (result) {
            case SignInService.Result.SignedIn s -> tokens(s.grant());
            case SignInService.Result.SecondFactorRequired r -> {
                var methods = r.methods().stream().map(m -> TwoFactorChallenge.MethodsEnum.fromValue(m.name())).toList();
                // The generated signature types the body as TokenResponse; the contract's 202 body is the challenge.
                yield (ResponseEntity) ResponseEntity.status(HttpStatus.ACCEPTED).cacheControl(CacheControl.noStore())
                        .body(new TwoFactorChallenge(r.challengeId(), methods));
            }
            case SignInService.Result.InvalidCredentials i -> throw new UnauthenticatedException("INVALID_CREDENTIALS");
            case SignInService.Result.Locked l -> throw new UnauthenticatedException("ACCOUNT_LOCKED", l.retryAfter());
        };
    }

    /** BR-SEC-010: password and second factor again; PASSWORD_AND_OTP is not offered yet. */
    @Override
    public ResponseEntity<TokenResponse> stepUp(StepUpRequest body) {
        TwoFactor.Method method = switch (body.getMethod()) {
            case PASSWORD_AND_TOTP -> TwoFactor.Method.TOTP;
            case PASSWORD_AND_RECOVERY_CODE -> TwoFactor.Method.RECOVERY_CODE;
            case PASSWORD_AND_OTP -> null;
        };
        var result = signIn.stepUp(new SignInService.StepUpAttempt(CurrentSession.get(), body.getSecret(), method,
                body.getCode(), clientIp()));
        return switch (result) {
            case SignInService.StepUpResult.SteppedUp s -> {
                var grant = s.grant();
                var tokens = new TokenResponse(grant.accessToken(), TokenResponse.TokenTypeEnum.BEARER,
                        secondsUntil(grant.accessExpiresAt()),
                        new ActiveContext(ActiveContext.TypeEnum.fromValue(grant.contextType().name())))
                        .stepUpUntil(grant.stepUpUntil().atOffset(ZoneOffset.UTC));
                yield ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(tokens);
            }
            case SignInService.StepUpResult.EnrolmentRequired e ->
                    throw new ForbiddenException("TWO_FACTOR_ENROLMENT_REQUIRED", "BR-SEC-010");
            case SignInService.StepUpResult.InvalidCredentials i -> throw new UnauthenticatedException("INVALID_CREDENTIALS");
            case SignInService.StepUpResult.Locked l -> throw new UnauthenticatedException("ACCOUNT_LOCKED", l.retryAfter());
            case SignInService.StepUpResult.SessionEnded e -> throw new UnauthenticatedException("SESSION_REVOKED");
        };
    }

    /** FR-AUTH-005: the same 202 for known and unknown identifiers (AC2). */
    @Override
    public ResponseEntity<VerificationChallenge> requestPasswordReset(PasswordResetRequest body) {
        OtpChallenges.Issued issued = recovery.request(body.getIdentifier(), clientIp());
        var dto = new VerificationChallenge(issued.id(), VerificationChallenge.ChannelEnum.fromValue(issued.channel().name()),
                issued.expiresAt().atOffset(ZoneOffset.UTC))
                .resendAvailableAt(issued.resendAvailableAt().atOffset(ZoneOffset.UTC));
        return ResponseEntity.status(HttpStatus.ACCEPTED).cacheControl(CacheControl.noStore()).body(dto);
    }

    @Override
    public ResponseEntity<Void> confirmPasswordReset(PasswordResetConfirmRequest body) {
        return switch (recovery.confirm(body.getChallengeId(), body.getCode(), body.getNewPassword(), clientIp())) {
            case CHANGED -> ResponseEntity.noContent().build();
            case INVALID -> throw new RuleViolationException("OTP_INVALID", null);
            case EXPIRED -> throw new RuleViolationException("OTP_EXPIRED", null);
            case ATTEMPTS_EXCEEDED -> throw new RuleViolationException("OTP_ATTEMPTS_EXCEEDED", null);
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
