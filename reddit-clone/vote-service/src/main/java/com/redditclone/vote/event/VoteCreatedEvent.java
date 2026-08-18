package com.redditclone.vote.event;

import java.time.Instant;

public record VoteCreatedEvent(
    Long userId,
    String targetType,
    String targetId,
    Integer direction,
    Long currentScore,
    Instant timestamp
) {}
