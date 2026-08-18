package com.redditclone.comment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Schema(description = "Placeholder request to vote on a comment")
public record VoteCommentRequest(
    @Min(value = -1, message = "Direction must be between -1 and 1")
    @Max(value = 1, message = "Direction must be between -1 and 1")
    @Schema(description = "Vote direction (1 for upvote, -1 for downvote, 0 to reset)", example = "1")
    int direction
) {}
