package com.redditclone.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Join community response")
public record JoinCommunityResponse(
    @Schema(description = "Resulting status: JOINED, PENDING, or ALREADY_MEMBER", example = "JOINED")
    String status,

    @Schema(description = "Descriptive message", example = "Successfully joined community")
    String message,

    @Schema(description = "Whether the user is currently an approved member")
    boolean joined,

    @Schema(description = "Current user role if member", example = "MEMBER")
    String userRole
) {}
