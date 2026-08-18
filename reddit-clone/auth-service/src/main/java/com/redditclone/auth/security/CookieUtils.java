package com.redditclone.auth.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseCookie;

import java.util.Arrays;
import java.util.Optional;

public final class CookieUtils {
    public static final String ACCESS_TOKEN_COOKIE_NAME = "jwt_access_token";
    public static final String REFRESH_TOKEN_COOKIE_NAME = "jwt_refresh_token";

    private CookieUtils() {}

    public static ResponseCookie createAccessTokenCookie(String token, long maxAgeSeconds, boolean secure, String sameSite, String domain) {
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(ACCESS_TOKEN_COOKIE_NAME, token)
            .httpOnly(true)
            .secure(secure)
            .path("/")
            .maxAge(maxAgeSeconds)
            .sameSite(sameSite != null ? sameSite : "Lax");

        if (domain != null && !domain.trim().isEmpty()) {
            builder.domain(domain.trim());
        }

        return builder.build();
    }

    public static ResponseCookie createRefreshTokenCookie(String token, long maxAgeSeconds, boolean secure, String sameSite, String domain) {
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(REFRESH_TOKEN_COOKIE_NAME, token)
            .httpOnly(true)
            .secure(secure)
            .path("/")
            .maxAge(maxAgeSeconds)
            .sameSite("Strict");

        if (domain != null && !domain.trim().isEmpty()) {
            builder.domain(domain.trim());
        }

        return builder.build();
    }

    public static ResponseCookie createCleanAccessTokenCookie(boolean secure, String domain) {
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(ACCESS_TOKEN_COOKIE_NAME, "")
            .httpOnly(true)
            .secure(secure)
            .path("/")
            .maxAge(0)
            .sameSite("Lax");

        if (domain != null && !domain.trim().isEmpty()) {
            builder.domain(domain.trim());
        }

        return builder.build();
    }

    public static ResponseCookie createCleanRefreshTokenCookie(boolean secure, String domain) {
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(REFRESH_TOKEN_COOKIE_NAME, "")
            .httpOnly(true)
            .secure(secure)
            .path("/")
            .maxAge(0)
            .sameSite("Strict");

        if (domain != null && !domain.trim().isEmpty()) {
            builder.domain(domain.trim());
        }

        return builder.build();
    }

    public static Optional<String> extractCookieValue(HttpServletRequest request, String cookieName) {
        if (request == null || request.getCookies() == null) {
            return Optional.empty();
        }

        return Arrays.stream(request.getCookies())
            .filter(c -> cookieName.equals(c.getName()))
            .map(Cookie::getValue)
            .filter(v -> v != null && !v.trim().isEmpty())
            .findFirst();
    }
}
