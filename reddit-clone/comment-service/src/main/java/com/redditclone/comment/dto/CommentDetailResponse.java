package com.redditclone.comment.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Detailed comment response including ancestor tree path")
public record CommentDetailResponse(
    @Schema(description = "The target comment")
    CommentResponse comment,

    @Schema(description = "List of ancestor comments from root down to parent")
    List<AncestorDto> ancestors,

    @Schema(description = "Total depth of comment from root", example = "3")
    int totalDepth,

    @Schema(description = "Whether the ancestor walk was truncated due to maximum depth limit", example = "false")
    boolean truncated
) {}
