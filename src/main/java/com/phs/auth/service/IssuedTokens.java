package com.phs.auth.service;

import com.phs.auth.dto.AccessTokenResponse;

/** What a sign-in or a refresh hands out. How the refresh token travels is up to the controller of each app. */
public record IssuedTokens(AccessTokenResponse accessToken, String refreshToken) {}
