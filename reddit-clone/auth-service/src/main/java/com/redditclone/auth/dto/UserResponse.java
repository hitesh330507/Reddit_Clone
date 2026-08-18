package com.redditclone.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

@Schema(description = "User profile response")
public record UserResponse(
    @Schema(description = "User ID", example = "1")
    long id,

    @Schema(description = "Username", example = "john_doe")
    String username,

    @Schema(description = "Email", example = "john@example.com")
    String email,

    @Schema(description = "User roles", example = "[\"ROLE_USER\"]")
    List<String> roles,

    @Schema(description = "Account creation timestamp")
    Instant createdAt
) {}
