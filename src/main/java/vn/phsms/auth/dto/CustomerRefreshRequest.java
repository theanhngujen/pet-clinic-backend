package vn.phsms.auth.dto;

import org.jspecify.annotations.Nullable;

/** The refresh token the mobile app was given last. Left out, it is refused like any other that does not work. */
public record CustomerRefreshRequest(@Nullable String refreshToken) {}
