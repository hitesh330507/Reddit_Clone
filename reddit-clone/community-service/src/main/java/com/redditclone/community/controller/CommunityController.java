package com.redditclone.community.controller;

import com.redditclone.community.dto.*;
import com.redditclone.community.service.CommunityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/communities", "/communities"})
@Tag(name = "Communities", description = "Community management endpoints")
public class CommunityController {
    private final CommunityService communityService;

    public CommunityController(CommunityService communityService) {
        this.communityService = communityService;
    }

    @PostMapping
    @Operation(summary = "Create a new community")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<ApiResponse<CommunityResponse>> createCommunity(
        @Valid @RequestBody CreateCommunityRequest request,
        @RequestHeader("X-User-Id") Long userId,
        @RequestHeader(value = "X-User-Name", required = false) String username
    ) {
        CommunityResponse response = communityService.createCommunity(request, userId, username);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.created("COMMUNITY_CREATE_SUCCESS", "Community created successfully", response));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get community details")
    public ResponseEntity<ApiResponse<CommunityResponse>> getCommunity(
        @PathVariable Long id,
        @RequestHeader(value = "X-User-Id", required = false) Long userId
    ) {
        CommunityResponse response = communityService.getCommunity(id, userId != null ? userId : 0L);
        return ResponseEntity.ok(ApiResponse.ok("COMMUNITY_FETCH_SUCCESS", "Community retrieved successfully", response));
    }

    @GetMapping
    @Operation(summary = "List communities (paginated, with optional visibility filter)")
    public ResponseEntity<ApiResponse<PagedResponse<CommunityResponse>>> listCommunities(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size,
        @RequestParam(required = false) String visibility,
        @RequestHeader(value = "X-User-Id", required = false) Long userId
    ) {
        Pageable pageable = PageRequest.of(page, size, org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "id"));
        Page<CommunityResponse> response = communityService.listCommunities(visibility, pageable, userId != null ? userId : 0L);
        return ResponseEntity.ok(ApiResponse.ok("COMMUNITY_LIST_FETCH_SUCCESS", "Communities retrieved successfully", PagedResponse.from(response)));
    }

    @GetMapping("/search")
    @Operation(summary = "Search communities by name or description")
    public ResponseEntity<ApiResponse<PagedResponse<CommunityResponse>>> searchCommunities(
        @RequestParam("q") String query,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestHeader(value = "X-User-Id", required = false) Long userId
    ) {
        Pageable pageable = PageRequest.of(page, size, org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "id"));
        Page<CommunityResponse> response = communityService.searchCommunities(query, pageable, userId != null ? userId : 0L);
        return ResponseEntity.ok(ApiResponse.ok("COMMUNITY_SEARCH_SUCCESS", "Communities search results retrieved successfully", PagedResponse.from(response)));
    }

    @PostMapping("/{id}/join")
    @Operation(summary = "Join a community or submit a join request for private communities")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<ApiResponse<JoinCommunityResponse>> joinCommunity(
        @PathVariable Long id,
        @RequestHeader("X-User-Id") Long userId,
        @RequestHeader(value = "X-User-Name", required = false) String username
    ) {
        JoinCommunityResponse response = communityService.joinCommunity(id, userId, username);
        return ResponseEntity.ok(ApiResponse.ok("COMMUNITY_JOIN_SUCCESS", "Community joined successfully or join request submitted", response));
    }

    @DeleteMapping("/{id}/join-requests")
    @Operation(summary = "Cancel a pending join request")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<ApiResponse<Void>> cancelJoinRequest(
        @PathVariable Long id,
        @RequestHeader("X-User-Id") Long userId
    ) {
        communityService.cancelJoinRequest(id, userId);
        return ResponseEntity.ok(ApiResponse.ok("COMMUNITY_JOIN_REQUEST_CANCELLED", "Join request cancelled successfully", null));
    }

    @PostMapping("/{id}/leave")
    @Operation(summary = "Leave a community")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<ApiResponse<Void>> leaveCommunity(
        @PathVariable Long id,
        @RequestHeader("X-User-Id") Long userId
    ) {
        communityService.leaveCommunity(id, userId);
        return ResponseEntity.ok(ApiResponse.ok("COMMUNITY_LEAVE_SUCCESS", "Left community successfully", null));
    }

    @GetMapping("/{id}/members")
    @Operation(summary = "List community members")
    public ResponseEntity<ApiResponse<PagedResponse<CommunityMemberResponse>>> listMembers(
        @PathVariable Long id,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<CommunityMemberResponse> response = communityService.listMembers(id, pageable);
        return ResponseEntity.ok(ApiResponse.ok("COMMUNITY_MEMBERS_FETCH_SUCCESS", "Community members retrieved successfully", PagedResponse.from(response)));
    }

    @PostMapping("/{id}/moderators")
    @Operation(summary = "Add a moderator (moderator-only)")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<ApiResponse<Void>> addModerator(
        @PathVariable Long id,
        @Valid @RequestBody AddModeratorRequest request,
        @RequestHeader("X-User-Id") Long userId
    ) {
        communityService.addModerator(id, userId, request);
        return ResponseEntity.ok(ApiResponse.ok("COMMUNITY_MODERATOR_ADDED_SUCCESS", "Moderator added successfully", null));
    }

    @DeleteMapping("/{id}/moderators/{targetUserId}")
    @Operation(summary = "Remove a moderator / demote to member (moderator-only)")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<ApiResponse<Void>> removeModerator(
        @PathVariable Long id,
        @PathVariable Long targetUserId,
        @RequestHeader("X-User-Id") Long userId
    ) {
        communityService.removeModerator(id, userId, targetUserId);
        return ResponseEntity.ok(ApiResponse.ok("COMMUNITY_MODERATOR_REMOVED_SUCCESS", "Moderator removed successfully", null));
    }

    @DeleteMapping("/{id}/members/{targetUserId}")
    @Operation(summary = "Kick/remove a member from community (moderator-only)")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<ApiResponse<Void>> kickMember(
        @PathVariable Long id,
        @PathVariable Long targetUserId,
        @RequestHeader("X-User-Id") Long userId
    ) {
        communityService.kickMember(id, userId, targetUserId);
        return ResponseEntity.ok(ApiResponse.ok("COMMUNITY_MEMBER_KICKED_SUCCESS", "Member removed from community successfully", null));
    }

    @GetMapping("/{id}/rules")
    @Operation(summary = "Get community rules")
    public ResponseEntity<ApiResponse<List<CommunityRuleResponse>>> getRules(@PathVariable Long id) {
        List<CommunityRuleResponse> response = communityService.getRules(id);
        return ResponseEntity.ok(ApiResponse.ok("COMMUNITY_RULES_FETCH_SUCCESS", "Community rules retrieved successfully", response));
    }

    @GetMapping("/{id}/join-requests")
    @Operation(summary = "List pending join requests (moderator only)")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<ApiResponse<PagedResponse<CommunityJoinRequestResponse>>> listJoinRequests(
        @PathVariable Long id,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestHeader("X-User-Id") Long userId
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<CommunityJoinRequestResponse> response = communityService.listPendingJoinRequests(id, userId, pageable);
        return ResponseEntity.ok(ApiResponse.ok("COMMUNITY_JOIN_REQUESTS_FETCH_SUCCESS", "Pending join requests retrieved successfully", PagedResponse.from(response)));
    }

    @PostMapping("/{id}/join-requests/{requestId}/approve")
    @Operation(summary = "Approve a join request (moderator only)")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<ApiResponse<Void>> approveJoinRequest(
        @PathVariable Long id,
        @PathVariable Long requestId,
        @RequestHeader("X-User-Id") Long userId
    ) {
        communityService.approveJoinRequest(id, requestId, userId);
        return ResponseEntity.ok(ApiResponse.ok("COMMUNITY_JOIN_REQUEST_APPROVED", "Join request approved successfully", null));
    }

    @PostMapping("/{id}/join-requests/{requestId}/reject")
    @Operation(summary = "Reject a join request (moderator only)")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<ApiResponse<Void>> rejectJoinRequest(
        @PathVariable Long id,
        @PathVariable Long requestId,
        @RequestHeader("X-User-Id") Long userId
    ) {
        communityService.rejectJoinRequest(id, requestId, userId);
        return ResponseEntity.ok(ApiResponse.ok("COMMUNITY_JOIN_REQUEST_REJECTED", "Join request rejected successfully", null));
    }

    @GetMapping("/{id}/can-access")
    @Operation(summary = "Check if user has access to view community content")
    public ResponseEntity<ApiResponse<CommunityAccessResponse>> canAccess(
        @PathVariable Long id,
        @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
        @RequestParam(value = "userId", required = false) Long paramUserId
    ) {
        Long targetUserId = headerUserId != null ? headerUserId : paramUserId;
        CommunityAccessResponse response = communityService.getAccessInfo(id, targetUserId != null ? targetUserId : 0L);
        return ResponseEntity.ok(ApiResponse.ok("COMMUNITY_ACCESS_INFO_SUCCESS", "Community access info retrieved successfully", response));
    }

    @GetMapping("/{id}/is-member")
    @Operation(summary = "Check if user is a member")
    public ResponseEntity<ApiResponse<Boolean>> isMember(
        @PathVariable Long id,
        @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
        @RequestParam(value = "userId", required = false) Long paramUserId
    ) {
        Long targetUserId = headerUserId != null ? headerUserId : paramUserId;
        if (targetUserId == null) {
            return ResponseEntity.ok(ApiResponse.ok("COMMUNITY_MEMBER_STATUS_SUCCESS", "Member status retrieved successfully", false));
        }
        boolean isMember = communityService.isMember(id, targetUserId);
        return ResponseEntity.ok(ApiResponse.ok("COMMUNITY_MEMBER_STATUS_SUCCESS", "Member status retrieved successfully", isMember));
    }

    @GetMapping("/{id}/is-moderator")
    @Operation(summary = "Check if user is a moderator")
    public ResponseEntity<ApiResponse<Boolean>> isModerator(
        @PathVariable Long id,
        @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
        @RequestParam(value = "userId", required = false) Long paramUserId
    ) {
        Long targetUserId = headerUserId != null ? headerUserId : paramUserId;
        if (targetUserId == null) {
            return ResponseEntity.ok(ApiResponse.ok("COMMUNITY_MODERATOR_STATUS_SUCCESS", "Moderator status retrieved successfully", false));
        }
        boolean isModerator = communityService.isModerator(id, targetUserId);
        return ResponseEntity.ok(ApiResponse.ok("COMMUNITY_MODERATOR_STATUS_SUCCESS", "Moderator status retrieved successfully", isModerator));
    }

    @GetMapping("/user/{userId}/communities")
    @Operation(summary = "Get all communities for a user")
    public ResponseEntity<ApiResponse<List<Long>>> getUserCommunities(@PathVariable Long userId) {
        List<Long> communityIds = communityService.getUserCommunityIds(userId);
        return ResponseEntity.ok(ApiResponse.ok("USER_COMMUNITIES_FETCH_SUCCESS", "User communities retrieved successfully", communityIds));
    }
}
