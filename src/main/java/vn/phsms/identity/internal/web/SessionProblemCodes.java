package vn.phsms.identity.internal.web;

import vn.phsms.identity.internal.session.SessionRejection;

/** The one mapping from a session rejection to its problem code (SDS 04 FI-03, FI-04). */
final class SessionProblemCodes {

    private SessionProblemCodes() {
    }

    static String of(SessionRejection reason) {
        return switch (reason) {
            case INVALID -> "TOKEN_INVALID";
            case EXPIRED -> "TOKEN_EXPIRED";
            case ENDED -> "SESSION_REVOKED";
        };
    }
}
