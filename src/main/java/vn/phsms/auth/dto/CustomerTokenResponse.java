package vn.phsms.auth.dto;

/**
 * An access token to send as {@code Authorization: Bearer <accessToken>}, valid for {@code expiresIn} seconds, and the
 * refresh token to exchange for the next ones, valid for 30 days and replaced on every use.
 */
public record CustomerTokenResponse(String accessToken, String tokenType, long expiresIn, String refreshToken) {

    public static CustomerTokenResponse of(AccessTokenResponse accessToken, String refreshToken) {
        return new CustomerTokenResponse(
                accessToken.accessToken(), accessToken.tokenType(), accessToken.expiresIn(), refreshToken);
    }
}
