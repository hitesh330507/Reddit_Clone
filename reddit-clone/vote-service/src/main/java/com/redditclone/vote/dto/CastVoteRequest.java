package com.redditclone.vote.dto;

import com.redditclone.vote.entity.Vote.TargetType;
import jakarta.validation.constraints.NotNull;

public class CastVoteRequest {

    @NotNull(message = "Target type must not be null")
    private TargetType targetType;

    @NotNull(message = "Target ID must not be null")
    private String targetId;

    @NotNull(message = "Direction must not be null")
    private Integer direction; // +1, -1, or 0

    public CastVoteRequest() {}

    public CastVoteRequest(TargetType targetType, String targetId, Integer direction) {
        this.targetType = targetType;
        this.targetId = targetId;
        this.direction = direction;
    }

    public TargetType getTargetType() { return targetType; }
    public void setTargetType(TargetType targetType) { this.targetType = targetType; }

    public String getTargetId() { return targetId; }
    public void setTargetId(String targetId) { this.targetId = targetId; }

    public Integer getDirection() { return direction; }
    public void setDirection(Integer direction) { this.direction = direction; }
}
