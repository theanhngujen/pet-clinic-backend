package vn.phsms.auth.dto;

import org.jspecify.annotations.Nullable;

/** The refresh token of the Sign-In to end. Left out, or no longer working, there is nothing to end. */
public record CustomerSignOutRequest(@Nullable String refreshToken) {}
