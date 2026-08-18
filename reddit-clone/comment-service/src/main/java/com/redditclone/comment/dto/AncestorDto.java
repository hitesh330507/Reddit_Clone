package com.redditclone.comment.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Ancestor comment in hierarchy path")
public record AncestorDto(
    @Schema(description = "Ancestor Comment ID", example = "60c72b2f9b1d8b2bad111111")
    String id,

    @Schema(description = "Ancestor Author ID (null if deleted)", example = "10")
    Long authorId,

    @Schema(description = "Ancestor content preview (null if deleted)", example = "Original parent comment snippet...")
    String contentSnippet,

    @Schema(description = "Relative depth from root (0 = root/top-level)", example = "0")
    int depth
) {}
