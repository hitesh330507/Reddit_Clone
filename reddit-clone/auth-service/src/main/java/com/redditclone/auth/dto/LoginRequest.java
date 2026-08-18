package com.redditclone.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "User login request")
public record LoginRequest(
    @Schema(description = "Username", example = "john_doe")
    @NotBlank(message = "username is required")
    String username,

    @Schema(description = "Password")
    @NotBlank(message = "password is required")
    String password
) {}
