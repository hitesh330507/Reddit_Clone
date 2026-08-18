package com.redditclone.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Logout response")
public record LogoutResponse(
    @Schema(description = "Logout message")
    String message,

    @Schema(description = "Username", example = "john_doe")
    String username
) {}
