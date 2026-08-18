package com.redditclone.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Community access verification response")
public record CommunityAccessResponse(
    @Schema(description = "Whether the user can access this community's content")
    boolean canAccess,

    @Schema(description = "Whether the user is an approved member")
    boolean isMember,

    @Schema(description = "Whether the user is a moderator")
    boolean isModerator,

    @Schema(description = "Community visibility", example = "PUBLIC")
    String visibility
) {}
