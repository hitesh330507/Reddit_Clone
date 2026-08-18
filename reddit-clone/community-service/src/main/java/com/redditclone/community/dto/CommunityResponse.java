package com.redditclone.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Community response")
public record CommunityResponse(
    @Schema(description = "Community ID", example = "1")
    long id,

    @Schema(description = "Community name", example = "r/technology")
    String name,

    @Schema(description = "Community description")
    String description,

    @Schema(description = "Community creator user ID")
    long createdBy,

    @Schema(description = "Visibility level", example = "PUBLIC")
    String visibility,

    @Schema(description = "Member count")
    long memberCount,

    @Schema(description = "Current user's role (null if not a member)", example = "MEMBER")
    String userRole,

    @Schema(description = "Whether the current user has a pending join request")
    boolean hasPendingRequest,

    @Schema(description = "Number of pending join requests (for moderators)")
    long pendingRequestCount,

    @Schema(description = "Creation timestamp")
    Instant createdAt
) {
    public CommunityResponse(
        long id,
        String name,
        String description,
        long createdBy,
        String visibility,
        long memberCount,
        String userRole,
        Instant createdAt
    ) {
        this(id, name, description, createdBy, visibility, memberCount, userRole, false, 0L, createdAt);
    }
}
