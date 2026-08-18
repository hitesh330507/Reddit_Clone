package com.redditclone.comment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Request to update an existing comment")
public record UpdateCommentRequest(
    @NotBlank(message = "Comment content cannot be blank")
    @Size(max = 10000, message = "Comment content cannot exceed 10000 characters")
    @Schema(description = "Updated comment content", example = "Updated comment with more insights.")
    String content
) {}
