package com.redditclone.comment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Request to create a comment or reply")
public record CreateCommentRequest(
    @NotBlank(message = "Comment content cannot be blank")
    @Size(max = 10000, message = "Comment content cannot exceed 10000 characters")
    @Schema(description = "Comment body content", example = "This is a thoughtful comment on the topic.")
    String content
) {}
