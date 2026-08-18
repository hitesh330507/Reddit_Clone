package com.redditclone.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "User registration request")
public record RegisterRequest(
    @Schema(description = "Unique username", example = "john_doe", minLength = 3, maxLength = 50)
    @NotBlank(message = "username is required")
    @Size(min = 3, max = 50, message = "username must be between 3 and 50 characters")
    String username,

    @Schema(description = "Valid email address", example = "john@example.com")
    @NotBlank(message = "email is required")
    @Email(message = "email must be a valid email address")
    String email,

    @Schema(description = "Password (at least 8 characters)", minLength = 8)
    @NotBlank(message = "password is required")
    @Size(min = 8, message = "password must be at least 8 characters")
    String password
) {}
