package vn.phsms.identity.internal.web;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import vn.phsms.api.AccountApi;
import vn.phsms.api.model.ListMySessions200Response;
import vn.phsms.api.model.OtpConfirmRequest;
import vn.phsms.api.model.RecoveryCodes;
import vn.phsms.api.model.SessionSummary;
import vn.phsms.api.model.TotpEnrolment;
import vn.phsms.api.model.TotpEnrolmentRequest;
import vn.phsms.identity.internal.session.SessionInfo;
import vn.phsms.identity.internal.session.Sessions;
import vn.phsms.identity.internal.session.VerifiedSession;
import vn.phsms.identity.internal.signin.SignInService;
import vn.phsms.identity.internal.twofactor.TwoFactor;
import vn.phsms.shared.ForbiddenException;
import vn.phsms.shared.NotFoundException;
import vn.phsms.shared.UnauthenticatedException;

/**
 * The caller's own account security (SDS 06 §2.4 account endpoints, any context): second factor and sessions
 * (FR-AUTH-006, FR-AUTH-007). Answers carry {@code Cache-Control: no-store}: they hold secrets or device details.
 */
@RestController
class AccountController implements AccountApi {

    private final TwoFactor twoFactor;
    private final SignInService signIn;
    private final Sessions sessions;
    private final Clock clock;

    AccountController(TwoFactor twoFactor, SignInService signIn, Sessions sessions, Clock clock) {
        this.twoFactor = twoFactor;
        this.signIn = signIn;
        this.sessions = sessions;
        this.clock = clock;
    }

    /** THR-12: the password again, so an access token alone cannot plant a second factor. */
    @Override
    public ResponseEntity<TotpEnrolment> enrolTotp(TotpEnrolmentRequest body) {
        String ip = ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest()
                .getRemoteAddr();
        return switch (signIn.startTotpEnrolment(CurrentSession.get().userId(), body.getPassword(), ip)) {
            case SignInService.EnrolmentResult.Started s -> ResponseEntity.status(HttpStatus.CREATED)
                    .cacheControl(CacheControl.noStore())
                    .body(new TotpEnrolment(s.enrolment().secret(), s.enrolment().otpauthUri()));
            case SignInService.EnrolmentResult.InvalidCredentials i ->
                    throw new UnauthenticatedException("INVALID_CREDENTIALS");
            case SignInService.EnrolmentResult.Locked l -> throw new UnauthenticatedException("ACCOUNT_LOCKED", l.retryAfter());
        };
    }

    @Override
    public ResponseEntity<RecoveryCodes> confirmTotp(OtpConfirmRequest body) {
        var codes = twoFactor.confirm(CurrentSession.get().userId(), body.getCode());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new RecoveryCodes(codes));
    }

    /** BR-SEC-010: removing the second factor needs a recent step-up. */
    @Override
    public ResponseEntity<Void> disableTotp() {
        VerifiedSession session = CurrentSession.get();
        if (!session.steppedUp(clock.instant())) {
            throw new ForbiddenException("STEP_UP_REQUIRED", "BR-SEC-010");
        }
        twoFactor.disable(session.userId());
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<ListMySessions200Response> listMySessions() {
        VerifiedSession caller = CurrentSession.get();
        var items = sessions.listActive(caller.userId()).stream().map(s -> summary(s, caller)).toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new ListMySessions200Response(items));
    }

    @Override
    public ResponseEntity<Void> revokeMySession(UUID sessionId) {
        if (!sessions.endOwn(CurrentSession.get().userId(), sessionId)) {
            throw new NotFoundException();
        }
        return ResponseEntity.noContent().build();
    }

    private static SessionSummary summary(SessionInfo s, VerifiedSession caller) {
        return new SessionSummary(s.sessionId(), SessionSummary.ContextTypeEnum.fromValue(s.contextType().name()),
                s.createdAt().atOffset(ZoneOffset.UTC), s.expiresAt().atOffset(ZoneOffset.UTC),
                s.sessionId().equals(caller.sessionId()))
                .userAgent(s.userAgent());
    }
}
