package com.redditclone.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Refresh token request")
public record RefreshTokenRequest(
    @Schema(description = "Refresh token (optional if transmitted via HttpOnly cookie)", example = "eyJhbGciOiJIUzI1NiIs...")
    String refreshToken
) {}
