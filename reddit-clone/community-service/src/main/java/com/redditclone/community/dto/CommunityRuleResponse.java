package com.redditclone.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Community rule response")
public record CommunityRuleResponse(
    @Schema(description = "Rule ID")
    long id,

    @Schema(description = "Rule title")
    String title,

    @Schema(description = "Rule description")
    String description,

    @Schema(description = "Display order")
    int orderIndex
) {}
