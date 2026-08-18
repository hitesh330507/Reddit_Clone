package com.redditclone.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Create community rule request")
public record CreateRuleRequest(
    @Schema(description = "Rule title", example = "Be respectful", maxLength = 200)
    @NotBlank(message = "title is required")
    @Size(max = 200)
    String title,

    @Schema(description = "Rule description", example = "Treat everyone with respect.", maxLength = 1000)
    @NotBlank(message = "description is required")
    @Size(max = 1000)
    String description,

    @Schema(description = "Display order index", example = "1")
    Integer orderIndex
) {}
