package com.redditclone.auth.controller;

import com.redditclone.auth.config.JwtProperties;
import com.redditclone.auth.dto.*;
import com.redditclone.auth.exception.InvalidTokenException;
import com.redditclone.auth.security.CookieUtils;
import com.redditclone.auth.security.TokenEncryptionService;
import com.redditclone.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/v1/auth", "/auth"})
@Tag(name = "Authentication", description = "Register, login, refresh, logout, and profile endpoints")
public class AuthController {
    private final AuthService authService;
    private final JwtProperties jwtProperties;
    private final TokenEncryptionService tokenEncryptionService;

    public AuthController(AuthService authService, JwtProperties jwtProperties, TokenEncryptionService tokenEncryptionService) {
        this.authService = authService;
        this.jwtProperties = jwtProperties;
        this.tokenEncryptionService = tokenEncryptionService;
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new user")
    public ResponseEntity<ApiResponse<UserResponse>> register(@Valid @RequestBody RegisterRequest request) {
        AuthResponse response = authService.register(request);
        HttpHeaders headers = createAuthCookieHeaders(response.accessToken(), response.refreshToken());
        UserResponse user = new UserResponse(
            response.userId(),
            response.username(),
            response.email(),
            response.roles(),
            java.time.Instant.now()
        );
        return ResponseEntity.status(HttpStatus.CREATED)
            .headers(headers)
            .body(ApiResponse.created("AUTH_REGISTER_SUCCESS", "User registered successfully", user));
    }

    @PostMapping("/login")
    @Operation(summary = "Login and receive JWT tokens securely via HttpOnly cookies")
    public ResponseEntity<ApiResponse<UserResponse>> login(@Valid @RequestBody LoginRequest request) {
        AuthResponse response = authService.login(request);
        HttpHeaders headers = createAuthCookieHeaders(response.accessToken(), response.refreshToken());
        UserResponse user = new UserResponse(
            response.userId(),
            response.username(),
            response.email(),
            response.roles(),
            null
        );
        return ResponseEntity.ok()
            .headers(headers)
            .body(ApiResponse.ok("AUTH_LOGIN_SUCCESS", "Login successful", user));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Refresh access token silently using HttpOnly cookie or request body")
    public ResponseEntity<ApiResponse<UserResponse>> refresh(
            HttpServletRequest request,
            @RequestBody(required = false) RefreshTokenRequest body) {
        String token = null;
        if (body != null && body.refreshToken() != null && !body.refreshToken().trim().isEmpty()) {
            token = body.refreshToken().trim();
        } else {
            token = CookieUtils.extractCookieValue(request, CookieUtils.REFRESH_TOKEN_COOKIE_NAME).orElse(null);
        }

        if (token == null || token.trim().isEmpty()) {
            throw new InvalidTokenException("Refresh token is required (via cookie or request body)");
        }

        AuthResponse response = authService.refresh(token);
        HttpHeaders headers = createAuthCookieHeaders(response.accessToken(), response.refreshToken());
        UserResponse user = new UserResponse(
            response.userId(),
            response.username(),
            response.email(),
            response.roles(),
            null
        );
        return ResponseEntity.ok()
            .headers(headers)
            .body(ApiResponse.ok("AUTH_REFRESH_SUCCESS", "Token refreshed successfully", user));
    }

    @PostMapping("/logout")
    @Operation(summary = "Logout — invalidates refresh token and clears HttpOnly cookies")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<ApiResponse<LogoutResponse>> logout(
            HttpServletRequest request,
            @RequestBody(required = false) RefreshTokenRequest body) {
        String token = null;
        if (body != null && body.refreshToken() != null && !body.refreshToken().trim().isEmpty()) {
            token = body.refreshToken().trim();
        } else {
            token = CookieUtils.extractCookieValue(request, CookieUtils.REFRESH_TOKEN_COOKIE_NAME).orElse(null);
        }

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = (authentication != null && authentication.isAuthenticated() && !"anonymousUser".equals(authentication.getName()))
            ? authentication.getName() : null;

        LogoutResponse response = authService.logout(token, username);
        SecurityContextHolder.clearContext();

        HttpHeaders headers = createCleanCookieHeaders();
        return ResponseEntity.ok()
            .headers(headers)
            .body(ApiResponse.ok("AUTH_LOGOUT_SUCCESS", "Logged out successfully", response));
    }

    @GetMapping("/me")
    @Operation(summary = "Get current authenticated user profile")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<ApiResponse<UserResponse>> getCurrentUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return ResponseEntity.ok(ApiResponse.ok("AUTH_PROFILE_SUCCESS", "User profile retrieved successfully", authService.getCurrentUser(username)));
    }

    @GetMapping({"/public-key", "/.well-known/jwks.json"})
    @Operation(summary = "Get public RSA key for token verification")
    public ResponseEntity<ApiResponse<java.util.Map<String, String>>> getPublicKey() {
        return ResponseEntity.ok(ApiResponse.ok("AUTH_PUBLIC_KEY_SUCCESS", "Public key retrieved successfully", java.util.Map.of(
            "algorithm", jwtProperties.getAlgorithm() != null ? jwtProperties.getAlgorithm() : "RS256",
            "publicKey", jwtProperties.getPublicKey() != null ? jwtProperties.getPublicKey() : ""
        )));
    }

    private HttpHeaders createAuthCookieHeaders(String accessToken, String refreshToken) {
        HttpHeaders headers = new HttpHeaders();
        long accessMaxAge = jwtProperties.getAccessTokenExpiryMs() / 1000;
        long refreshMaxAge = jwtProperties.getRefreshTokenExpiryMs() / 1000;

        ResponseCookie accessCookie = CookieUtils.createAccessTokenCookie(
            accessToken,
            accessMaxAge,
            jwtProperties.isCookieSecure(),
            jwtProperties.getCookieSameSite(),
            jwtProperties.getCookieDomain()
        );

        ResponseCookie refreshCookie = CookieUtils.createRefreshTokenCookie(
            refreshToken,
            refreshMaxAge,
            jwtProperties.isCookieSecure(),
            jwtProperties.getCookieSameSite(),
            jwtProperties.getCookieDomain()
        );

        headers.add(HttpHeaders.SET_COOKIE, accessCookie.toString());
        headers.add(HttpHeaders.SET_COOKIE, refreshCookie.toString());
        return headers;
    }

    private HttpHeaders createCleanCookieHeaders() {
        HttpHeaders headers = new HttpHeaders();
        ResponseCookie cleanAccess = CookieUtils.createCleanAccessTokenCookie(
            jwtProperties.isCookieSecure(),
            jwtProperties.getCookieDomain()
        );
        ResponseCookie cleanRefresh = CookieUtils.createCleanRefreshTokenCookie(
            jwtProperties.isCookieSecure(),
            jwtProperties.getCookieDomain()
        );
        headers.add(HttpHeaders.SET_COOKIE, cleanAccess.toString());
        headers.add(HttpHeaders.SET_COOKIE, cleanRefresh.toString());
        return headers;
    }
}
