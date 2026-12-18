package vn.phsms.auth.dto;

/** An access token to send as {@code Authorization: Bearer <accessToken>}, valid for {@code expiresIn} seconds. */
public record AccessTokenResponse(String accessToken, String tokenType, long expiresIn) {}
