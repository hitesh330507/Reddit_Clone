package com.redditclone.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Add moderator request")
public record AddModeratorRequest(
    @Schema(description = "User ID to promote", example = "2")
    @NotNull(message = "userId is required")
    Long userId
) {}
