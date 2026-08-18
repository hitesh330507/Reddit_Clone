package com.redditclone.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Community member response")
public record CommunityMemberResponse(
    @Schema(description = "Member ID")
    long id,

    @Schema(description = "User ID")
    long userId,

    @Schema(description = "Username", example = "alice")
    String username,

    @Schema(description = "Member role", example = "MEMBER")
    String role,

    @Schema(description = "Join timestamp")
    Instant joinedAt
) {}
