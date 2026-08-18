package com.redditclone.vote.service;

import com.redditclone.vote.dto.CastVoteRequest;
import com.redditclone.vote.dto.VoteResponse;
import com.redditclone.vote.entity.Vote;
import com.redditclone.vote.entity.Vote.TargetType;
import com.redditclone.vote.repository.VoteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VoteServiceTest {

    @Mock
    private VoteRepository voteRepository;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private VoteService voteService;

    @BeforeEach
    void setUp() {
        voteService = new VoteService(voteRepository, redisTemplate);
    }

    @Test
    @DisplayName("Should create new UP vote and increment Redis score by 1")
    void shouldCreateNewUpvote() {
        when(voteRepository.findByUserIdAndTargetTypeAndTargetId(1L, TargetType.POST, "100"))
            .thenReturn(Optional.empty());
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment("post:100:score", 1)).thenReturn(1L);

        CastVoteRequest request = new CastVoteRequest(TargetType.POST, "100", 1);
        VoteResponse response = voteService.castVote(1L, request);

        assertNotNull(response);
        assertEquals(1, response.userVote());
        assertEquals(1L, response.currentScore());

        verify(voteRepository).save(any(Vote.class));
        verify(valueOperations).increment("post:100:score", 1);
    }

    @Test
    @DisplayName("Should toggle off existing UP vote when UP is clicked again (neutralize)")
    void shouldToggleOffVote() {
        Vote existing = new Vote(1L, TargetType.POST, "100", 1);

        when(voteRepository.findByUserIdAndTargetTypeAndTargetId(1L, TargetType.POST, "100"))
            .thenReturn(Optional.of(existing));
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment("post:100:score", -1)).thenReturn(0L);

        CastVoteRequest request = new CastVoteRequest(TargetType.POST, "100", 1);
        VoteResponse response = voteService.castVote(1L, request);

        assertNotNull(response);
        assertEquals(0, response.userVote());
        assertEquals(0L, response.currentScore());

        verify(voteRepository).delete(existing);
        verify(valueOperations).increment("post:100:score", -1);
    }

    @Test
    @DisplayName("Should switch vote from UP (+1) to DOWN (-1) with delta of -2")
    void shouldSwitchVote() {
        Vote existing = new Vote(1L, TargetType.POST, "100", 1);

        when(voteRepository.findByUserIdAndTargetTypeAndTargetId(1L, TargetType.POST, "100"))
            .thenReturn(Optional.of(existing));
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment("post:100:score", -2)).thenReturn(-1L);

        CastVoteRequest request = new CastVoteRequest(TargetType.POST, "100", -1);
        VoteResponse response = voteService.castVote(1L, request);

        assertNotNull(response);
        assertEquals(-1, response.userVote());
        assertEquals(-1L, response.currentScore());

        assertEquals(-1, existing.getDirection());
        verify(voteRepository).save(existing);
        verify(valueOperations).increment("post:100:score", -2);
    }
}
