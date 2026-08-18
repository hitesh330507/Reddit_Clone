package com.redditclone.post.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Post response")
public record PostResponse(
    @Schema(description = "Post ID")
    long id,

    @Schema(description = "Author user ID")
    long authorId,

    @Schema(description = "Author username")
    String authorUsername,

    @Schema(description = "Community ID")
    long communityId,

    @Schema(description = "Community name")
    String communityName,

    @Schema(description = "Post title")
    String title,

    @Schema(description = "Post body content")
    String body,

    @Schema(description = "Post type (TEXT, LINK, IMAGE)")
    String postType,

    @Schema(description = "Post score (upvotes - downvotes)")
    long score,

    @Schema(description = "Comment count")
    long commentCount,

    @Schema(description = "Is post deleted")
    boolean deleted,

    @Schema(description = "Creation timestamp")
    Instant createdAt,

    @Schema(description = "Last update timestamp")
    Instant updatedAt
) {}
