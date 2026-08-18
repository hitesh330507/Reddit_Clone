package com.redditclone.post.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Create post request")
public record CreatePostRequest(
    @Schema(description = "Post title", example = "Best programming language?")
    @NotBlank(message = "title is required")
    @Size(min = 3, max = 300)
    String title,

    @Schema(description = "Post body/content")
    @NotBlank(message = "body is required")
    @Size(min = 1, max = 100000)
    String body,

    @Schema(description = "Community ID")
    @NotNull(message = "communityId is required")
    Long communityId,

    @Schema(description = "Post type (TEXT, LINK, IMAGE)", example = "TEXT")
    @Size(max = 50)
    String postType
) {}

