package com.redditclone.vote.controller;

import com.redditclone.vote.dto.ApiResponse;
import com.redditclone.vote.dto.CastVoteRequest;
import com.redditclone.vote.dto.VoteResponse;
import com.redditclone.vote.dto.VoteStatusDto;
import com.redditclone.vote.entity.Vote.TargetType;
import com.redditclone.vote.service.VoteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/votes", "/api/v1/votes"})
@Tag(name = "Votes", description = "Endpoints for casting votes and retrieving score status on posts and comments")
public class VoteController {

    private final VoteService voteService;

    public VoteController(VoteService voteService) {
        this.voteService = voteService;
    }

    @PostMapping
    @Operation(summary = "Cast or toggle a vote on a post or comment")
    public ResponseEntity<ApiResponse<VoteResponse>> castVote(
        @RequestHeader(value = "X-User-Id", required = false) Long userId,
        @Valid @RequestBody CastVoteRequest request
    ) {
        if (userId == null) {
            userId = 1L; // Fallback for dev testing
        }
        VoteResponse response = voteService.castVote(userId, request);
        return ResponseEntity.ok(ApiResponse.ok("VOTE_CAST_SUCCESS", "Vote cast successfully", response));
    }

    @GetMapping("/status")
    @Operation(summary = "Get vote status and scores for a list of targets")
    public ResponseEntity<ApiResponse<List<VoteStatusDto>>> getVoteStatus(
        @RequestHeader(value = "X-User-Id", required = false) Long userId,
        @RequestParam TargetType targetType,
        @RequestParam List<String> targetIds
    ) {
        List<VoteStatusDto> status = voteService.getVoteStatus(userId, targetType, targetIds);
        return ResponseEntity.ok(ApiResponse.ok("VOTE_STATUS_FETCH_SUCCESS", "Vote status retrieved successfully", status));
    }
}
