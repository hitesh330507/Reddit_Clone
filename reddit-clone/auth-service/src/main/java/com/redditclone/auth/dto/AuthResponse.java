package com.redditclone.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Authentication response with tokens")
public record AuthResponse(
    @Schema(description = "User ID", example = "1")
    Long userId,

    @Schema(description = "JWT access token", example = "eyJhbGciOiJIUzI1NiIs...")
    String accessToken,

    @Schema(description = "Refresh token for getting new access tokens")
    String refreshToken,

    @Schema(description = "Token type", example = "Bearer")
    String tokenType,

    @Schema(description = "Access token expiration time in milliseconds")
    long accessTokenExpiresIn,

    @Schema(description = "Username", example = "john_doe")
    String username,

    @Schema(description = "User email", example = "john@example.com")
    String email,

    @Schema(description = "User roles", example = "[\"ROLE_USER\"]")
    List<String> roles
) {}
