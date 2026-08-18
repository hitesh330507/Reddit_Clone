package com.redditclone.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Community join request response")
public record CommunityJoinRequestResponse(
    @Schema(description = "Request ID")
    long id,

    @Schema(description = "Community ID")
    long communityId,

    @Schema(description = "User ID")
    long userId,

    @Schema(description = "Username")
    String username,

    @Schema(description = "Request Status", example = "PENDING")
    String status,

    @Schema(description = "Request creation timestamp")
    Instant createdAt
) {}
