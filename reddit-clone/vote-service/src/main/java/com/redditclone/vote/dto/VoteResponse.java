package com.redditclone.vote.dto;

import com.redditclone.vote.entity.Vote.TargetType;

public record VoteResponse(
    TargetType targetType,
    String targetId,
    Integer userVote,
    Long currentScore
) {}
