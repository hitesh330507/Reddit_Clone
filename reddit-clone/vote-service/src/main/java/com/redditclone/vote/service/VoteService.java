package com.redditclone.vote.service;

import com.redditclone.vote.dto.CastVoteRequest;
import com.redditclone.vote.dto.VoteResponse;
import com.redditclone.vote.dto.VoteStatusDto;
import com.redditclone.vote.entity.Vote;
import com.redditclone.vote.entity.Vote.TargetType;
import com.redditclone.vote.repository.VoteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class VoteService {

    private static final Logger log = LoggerFactory.getLogger(VoteService.class);

    private final VoteRepository voteRepository;
    private final StringRedisTemplate redisTemplate;

    public VoteService(
        VoteRepository voteRepository,
        StringRedisTemplate redisTemplate
    ) {
        this.voteRepository = voteRepository;
        this.redisTemplate = redisTemplate;
    }

    @Transactional
    public VoteResponse castVote(Long userId, CastVoteRequest request) {
        TargetType targetType = request.getTargetType();
        String targetId = request.getTargetId();
        int requestedDirection = request.getDirection() > 0 ? 1 : (request.getDirection() < 0 ? -1 : 0);

        Optional<Vote> existingOpt = voteRepository.findByUserIdAndTargetTypeAndTargetId(userId, targetType, targetId);

        int delta;
        int resultingUserVote;

        if (existingOpt.isPresent()) {
            Vote existing = existingOpt.get();
            int currentDirection = existing.getDirection();

            if (requestedDirection == currentDirection || requestedDirection == 0) {
                // Toggling off vote -> neutral
                delta = -currentDirection;
                resultingUserVote = 0;
                voteRepository.delete(existing);
                log.info("Toggled off vote for user {} on {} {}", userId, targetType, targetId);
            } else {
                // Switching vote direction (e.g. +1 to -1 or -1 to +1)
                delta = requestedDirection - currentDirection;
                resultingUserVote = requestedDirection;
                existing.setDirection(requestedDirection);
                voteRepository.save(existing);
                log.info("Switched vote from {} to {} for user {} on {} {}", currentDirection, requestedDirection, userId, targetType, targetId);
            }
        } else {
            if (requestedDirection != 0) {
                // Brand new vote
                delta = requestedDirection;
                resultingUserVote = requestedDirection;
                Vote newVote = new Vote(userId, targetType, targetId, requestedDirection);
                voteRepository.save(newVote);
                log.info("Created new vote {} for user {} on {} {}", requestedDirection, userId, targetType, targetId);
            } else {
                delta = 0;
                resultingUserVote = 0;
            }
        }

        // Atomically update score in Redis
        String scoreKey = buildScoreKey(targetType, targetId);
        Long newScore = redisTemplate.opsForValue().increment(scoreKey, delta);

        return new VoteResponse(
            targetType,
            targetId,
            resultingUserVote,
            newScore != null ? newScore : 0L
        );
    }

    @Transactional(readOnly = true)
    public List<VoteStatusDto> getVoteStatus(Long userId, TargetType targetType, List<String> targetIds) {
        if (targetIds == null || targetIds.isEmpty()) {
            return Collections.emptyList();
        }

        Map<String, Integer> userVotes = new HashMap<>();
        if (userId != null) {
            List<Vote> votes = voteRepository.findByUserIdAndTargetTypeAndTargetIdIn(userId, targetType, targetIds);
            for (Vote v : votes) {
                userVotes.put(v.getTargetId(), v.getDirection());
            }
        }

        List<String> scoreKeys = targetIds.stream()
            .map(id -> buildScoreKey(targetType, id))
            .toList();

        List<String> rawScores = redisTemplate.opsForValue().multiGet(scoreKeys);

        List<VoteStatusDto> result = new ArrayList<>();
        for (int i = 0; i < targetIds.size(); i++) {
            String id = targetIds.get(i);
            long score = 0L;
            if (rawScores != null && i < rawScores.size() && rawScores.get(i) != null) {
                try {
                    score = Long.parseLong(rawScores.get(i));
                } catch (NumberFormatException ignored) {}
            }

            result.add(new VoteStatusDto(
                targetType,
                id,
                userVotes.getOrDefault(id, 0),
                score
            ));
        }

        return result;
    }

    private String buildScoreKey(TargetType targetType, String targetId) {
        return targetType == TargetType.POST ? "post:" + targetId + ":score" : "comment:" + targetId + ":score";
    }
}
