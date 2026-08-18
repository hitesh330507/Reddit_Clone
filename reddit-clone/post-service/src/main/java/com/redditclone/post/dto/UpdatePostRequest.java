package com.redditclone.post.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Update post request")
public record UpdatePostRequest(
    @Schema(description = "Updated post title")
    @NotBlank(message = "title is required")
    @Size(min = 3, max = 300)
    String title,

    @Schema(description = "Updated post body/content")
    @NotBlank(message = "body is required")
    @Size(min = 1, max = 100000)
    String body
) {}
