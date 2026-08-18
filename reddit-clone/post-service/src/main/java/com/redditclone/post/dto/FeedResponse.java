package com.redditclone.post.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Feed response containing multiple posts")
public record FeedResponse(
    @Schema(description = "List of posts")
    List<PostResponse> posts,

    @Schema(description = "Current page number")
    int page,

    @Schema(description = "Page size")
    int size,

    @Schema(description = "Total posts available")
    long totalElements,

    @Schema(description = "Total pages")
    int totalPages,

    @Schema(description = "Whether this is the last page")
    boolean isLastPage
) {}
