# Refresh tokens: a cookie for the web app, the body for the mobile app, and 30 seconds of grace

Access tokens last 15 minutes, so each Sign-In also holds a refresh token that lasts 30 days, counted again from every use. The React web app receives it only as an `HttpOnly`, `Secure`, `SameSite=Strict` cookie, because a script injected into a page can read anything the page itself can. The Flutter app has no such risk and no browser to keep cookies, so it receives the token in the response body and keeps it in the device's secure storage.

A refresh token is replaced on every use, and using a spent one again is a sign of theft that revokes all of that person's Sign-Ins. Within 30 seconds of its first use, however, a spent token still answers with a new one. Two tabs of the web app share one cookie and may refresh at once, and a phone that loses its connection never sees the answer and sends the old token again. Without the grace period either would sign the person out everywhere.

## Considered Options

- The refresh token in the body for both apps: rejected because the web app would have to keep it where scripts can read it.
- A cookie for both apps: rejected because the mobile app would need a cookie store only for this.
- No grace period, with each app sending one refresh at a time: rejected because that does not help when the answer is lost on the way.

## Consequences

- The web app runs on the same site as the API, directly or behind a proxy. On another site the browser would not send the cookie.
- The web app keeps its access token in memory only, and asks for a new one after a page reload.
- A thief who uses a stolen token within 30 seconds of its owner is not detected.
- A refresh token of a Sign-In that is already revoked is only refused. A thief who sends the stolen copy again cannot end the Sign-In its owner has started since.
- Signing out ends the Sign-In of whichever of its refresh tokens is sent, also a spent one, and never the person's other Sign-Ins. An expired token is deleted within about an hour, and signing out with it then does nothing.
- Access tokens are not revoked. After a sign-out, a password reset or a detected reuse they work until they expire, at most 15 minutes later. A deactivated staff member is refused at once, because every request reads the staff member again. So is a Customer whose Customer Account was closed (ADR 0001), because every request for their records reads the account.
