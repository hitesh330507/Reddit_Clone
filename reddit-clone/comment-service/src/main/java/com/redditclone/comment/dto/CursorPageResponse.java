package com.redditclone.comment.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Cursor-paginated response")
public record CursorPageResponse<T>(
    @Schema(description = "List of items in current page")
    List<T> items,

    @Schema(description = "Cursor string to pass for the next page, null if no more items", example = "eyJzIjo0MiwiaWQiOiI2MGMyYjJmOSJ9")
    String nextCursor,

    @Schema(description = "Whether there are more items to fetch", example = "true")
    boolean hasMore
) {}
